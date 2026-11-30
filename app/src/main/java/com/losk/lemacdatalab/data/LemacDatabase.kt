package com.losk.lemacdatalab.data

import android.content.Context
import androidx.room.Room
import com.losk.lemacdatalab.data.room.*
import com.losk.lemacdatalab.data.security.Cifrador
import com.losk.lemacdatalab.data.security.KeystoreCifrador
import com.losk.lemacdatalab.model.*
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Fuente de datos local sobre Room (SQLite).
 *
 * Flujo de datos: ViewModel → LemacRepository → LemacDatabase → DAO (RegistroDao, ...) → Room → SQLite.
 * Todas las consultas privadas se limitan al propietario. Ejecutar en Dispatchers.IO (Room no permite
 * consultas en el hilo principal). La base se abre y se siembra la primera vez que se usa (lazy).
 */
class LemacDatabase(
    context: Context,
    name: String = "lemac_room.db",
    private val cifrador: Cifrador = KeystoreCifrador()
) {
    private val appContext = context.applicationContext
    private val lazyRoom = lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, name)
            // Datos solo sintéticos: si cambia el esquema, se recrea la base en vez de migrarla.
            .fallbackToDestructiveMigration(true)
            .build()
            .also { sembrar(it) }
    }
    private val room: AppDatabase get() = lazyRoom.value

    fun close() { if (lazyRoom.isInitialized()) lazyRoom.value.close() }

    /** Primera apertura: cuentas de demostración, su objetivo predefinido y el catálogo sintético. */
    private fun sembrar(db: AppDatabase) {
        db.runInTransaction(Runnable {
            if (db.cuentaDao().contar() == 0) {
                crearCuenta(db, "demo", "Demo12345!", false)
                crearCuenta(db, "contenidos_demo", "Demo12345!", true)
                CatalogoInicial.recursos.forEach { db.recursoDao().guardar(it.aEntidad()) }
            }
        })
    }

    private fun hash(password: String, salt: ByteArray): ByteArray = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(password.toCharArray(), salt, 120_000, 256)).encoded

    /** Crea la cuenta y le asigna su objetivo predefinido (contraparte 4.2). */
    private fun crearCuenta(db: AppDatabase, alias: String, password: String, admin: Boolean): Cuenta {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cuenta = Cuenta(UUID.randomUUID().toString(), alias, admin)
        db.cuentaDao().insertar(CuentaEntity(
            id = cuenta.id, alias = alias, admin = admin,
            salt = Base64.getEncoder().encodeToString(salt),
            hash = Base64.getEncoder().encodeToString(hash(password, salt))
        ))
        db.objetivoDao().guardar(CatalogoInicial.objetivoPredefinido(cuenta.id, alias).aEntidad(cuenta.id))
        return cuenta
    }

    fun registrar(alias: String, password: String): Cuenta {
        require(Validaciones.credenciales(alias, password) == null) { Validaciones.credenciales(alias, password)!! }
        require(room.cuentaDao().buscarPorAlias(alias.trim()) == null) { "Ese alias ya existe en este dispositivo." }
        var cuenta: Cuenta? = null
        room.runInTransaction(Runnable { cuenta = crearCuenta(room, alias.trim(), password, false) })
        return cuenta!!
    }

    fun autenticar(alias: String, password: String): Cuenta {
        val c = room.cuentaDao().buscarPorAlias(alias.trim())
        require(c != null) { "Alias o contraseña incorrectos." }
        val salt = Base64.getDecoder().decode(c.salt)
        val esperado = Base64.getDecoder().decode(c.hash)
        require(MessageDigest.isEqual(esperado, hash(password, salt))) { "Alias o contraseña incorrectos." }
        return Cuenta(c.id, c.alias, c.admin)
    }

    fun cuenta(id: String): Cuenta? = room.cuentaDao().buscarPorId(id)?.let { Cuenta(it.id, it.alias, it.admin) }

    // ---- Cifrado de los textos libres (se cifra al guardar y se descifra al leer) ----

    private fun RegistroEntity.cifrada() = copy(
        categoria = cifrador.cifrar(categoria), contexto = cifrador.cifrar(contexto),
        estrategia = cifrador.cifrar(estrategia), nota = cifrador.cifrar(nota)
    )

    private fun RegistroEntity.descifrada() = copy(
        categoria = cifrador.descifrar(categoria), contexto = cifrador.descifrar(contexto),
        estrategia = cifrador.descifrar(estrategia), nota = cifrador.descifrar(nota)
    )

    // ---- Read ----
    fun registros(owner: String): List<Registro> = room.registroDao().listar(owner).map { it.descifrada().aDominio() }
    fun objetivos(owner: String): List<Objetivo> = room.objetivoDao().listar(owner).map { it.aDominio() }
    fun recursos(): List<Recurso> = room.recursoDao().listar(OWNER_CATALOGO).map { it.aDominio() }

    /** Versiones anteriores de todos los registros de la cuenta, agrupadas por registro (más reciente primero). */
    fun versiones(owner: String): Map<String, List<VersionRegistro>> =
        room.registroVersionDao().listar(owner)
            .map { v -> v.registroId to VersionRegistro(v.fechaVersion, registroDeJson(JSONObject(cifrador.descifrar(v.datos)), owner)) }
            .groupBy({ it.first }, { it.second })

    // ---- Consentimiento informado ----
    fun consentimiento(owner: String): Consentimiento? =
        room.consentimientoDao().buscar(owner)?.let { Consentimiento(it.version, it.fechaAceptacion) }

    fun aceptarConsentimiento(owner: String, version: String, fecha: Long = System.currentTimeMillis()) {
        room.consentimientoDao().guardar(ConsentimientoEntity(owner, version, fecha))
    }

    // ---- Create / Update / Delete lógico ----

    /**
     * Guarda un registro nuevo o corregido.
     * - Valida con las mismas reglas del formulario (defensa final: no se guardan registros inválidos).
     * - Un solo registro por persona, día y ámbito.
     * - Al corregir, guarda la versión anterior y marca el registro como «editado».
     */
    @Synchronized fun guardarRegistro(owner: String, r: Registro, ahora: Long = System.currentTimeMillis()) {
        require(r.usuarioId == owner) { "Solo puedes modificar tus propios registros." }
        val dao = room.registroDao()
        require(!dao.existeDeOtro(r.id, owner)) { "El registro no pertenece a esta cuenta." }
        val previo = dao.buscar(r.id, owner)?.descifrada()?.aDominio()

        if (r.eliminado) {
            require(previo != null) { "El registro que quieres eliminar no existe." }
            dao.marcarEliminado(r.id, owner, ahora)
            return
        }

        val error = Validaciones.registro(r)
        require(error == null) { error!! }
        if (previo == null) {
            val delDia = Reglas.registroDelDia(registros(owner), r.ambito, r.fecha)
            require(delDia == null) { "Ya existe un registro de ${r.ambito.titulo} para ese día. Corrígelo desde el historial." }
        }
        if (r.objetivoId != null) {
            require(r.objetivoId == previo?.objetivoId || objetivos(owner).any { it.id == r.objetivoId && !it.eliminado }) { "El objetivo no está disponible para esta cuenta." }
        }

        val nuevo = r.copy(
            revision = (previo?.revision ?: 0) + 1,
            pendiente = true,
            modificado = ahora,
            editado = previo != null || r.editado
        )
        room.runInTransaction(Runnable {
            if (previo != null) {
                // «Nada se pierde sin rastro»: se guarda la versión anterior con su fecha.
                room.registroVersionDao().insertar(RegistroVersionEntity(
                    registroId = previo.id, owner = owner, fechaVersion = previo.modificado,
                    datos = cifrador.cifrar(previo.json().toString())
                ))
                dao.actualizar(nuevo.aEntidad(owner).cifrada())
            } else {
                dao.insertar(nuevo.aEntidad(owner).cifrada())
            }
        })
    }

    /** El objetivo es predefinido: el usuario solo puede ajustar su descripción y estado. */
    @Synchronized fun guardarObjetivo(owner: String, o: Objetivo) {
        val dao = room.objetivoDao()
        require(o.usuarioId == owner && !dao.existeDeOtro(o.id, owner)) { "El objetivo no pertenece a esta cuenta." }
        require(dao.buscar(o.id, owner) != null) { "El objetivo viene definido en tu perfil; no se pueden crear objetivos nuevos." }
        require(o.descripcion.trim().length in 3..200 && o.meta in 1..100 && o.estado in listOf("En curso", "Cumplido", "No cumplido")) { "Usa una descripción de 3 a 200 caracteres." }
        val revision = (dao.buscar(o.id, owner)?.revision ?: 0) + 1
        dao.guardar(o.copy(revision = revision, pendiente = true).aEntidad(owner))
    }

    @Synchronized fun guardarRecurso(actor: Cuenta, r: Recurso) {
        require(cuenta(actor.id)?.administrador == true) { "Se requiere el rol responsable de contenidos." }
        require(!Validaciones.esCatalogoBase(r.id)) { "El catálogo base no se edita ni se elimina. Crea un recurso nuevo." }
        val error = Validaciones.recurso(r)
        require(error == null) { error!! }
        val dao = room.recursoDao()
        val revision = (dao.buscar(r.id, OWNER_CATALOGO)?.revision ?: 0) + 1
        dao.guardar(r.copy(revision = revision, pendiente = true).aEntidad())
    }

    /**
     * Aplica la respuesta de POST /sync.
     * ACK condicional: una edición local hecha después del envío conserva su estado pendiente.
     * Todo ocurre en una transacción: si algo falla, no se aplica ningún cambio.
     */
    @Synchronized fun aplicarSincronizacion(owner: String, response: JSONObject, enviados: Map<String, Map<String, Int>>) {
        val db = room
        db.runInTransaction(Runnable {
            for (tabla in listOf("objetivos", "registros", "recursos")) {
                val scopeOwner = if (tabla == "recursos") OWNER_CATALOGO else owner
                val arr = response.getJSONArray(tabla)
                val enviadosTabla = enviados[tabla].orEmpty()
                for (i in 0 until arr.length()) {
                    val payload = arr.getJSONObject(i)
                    val id = payload.getString("id")
                    when (tabla) {
                        "objetivos" -> {
                            val dao = db.objetivoDao()
                            require(!dao.existeDeOtro(id, scopeOwner)) { MSG_OTRA_CUENTA }
                            val actual = dao.buscar(id, scopeOwner)
                            val revision = actual?.revision ?: 1
                            if (debeAplicar(actual?.pending ?: false, enviadosTabla[id], revision))
                                dao.guardar(objetivoDeJson(payload, scopeOwner, revision, false).aEntidad(scopeOwner))
                        }
                        "registros" -> {
                            val dao = db.registroDao()
                            require(!dao.existeDeOtro(id, scopeOwner)) { MSG_OTRA_CUENTA }
                            val actual = dao.buscar(id, scopeOwner)
                            val revision = actual?.revision ?: 1
                            if (debeAplicar(actual?.pending ?: false, enviadosTabla[id], revision))
                                dao.insertar(registroDeJson(payload, scopeOwner, revision, false).aEntidad(scopeOwner).cifrada())
                        }
                        else -> {
                            val dao = db.recursoDao()
                            require(!dao.existeDeOtro(id, scopeOwner)) { MSG_OTRA_CUENTA }
                            val actual = dao.buscar(id, scopeOwner)
                            val revision = actual?.revision ?: 1
                            if (debeAplicar(actual?.pending ?: false, enviadosTabla[id], revision))
                                dao.guardar(recursoDeJson(payload, revision, false).aEntidad())
                        }
                    }
                }
            }
        })
    }

    /** Se aplica lo que responde el servidor salvo que haya una edición local posterior al envío. */
    private fun debeAplicar(pendienteLocal: Boolean, revisionEnviada: Int?, revisionLocal: Int) =
        !pendienteLocal || revisionEnviada == revisionLocal

    private companion object {
        const val MSG_OTRA_CUENTA = "La API devolvió un identificador de otra cuenta."
    }
}
