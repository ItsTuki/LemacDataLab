package com.losk.lemacdatalab.data

import android.content.Context
import com.losk.lemacdatalab.data.remote.RetrofitClient
import com.losk.lemacdatalab.data.remote.aDominio
import com.losk.lemacdatalab.data.security.Cifrador
import com.losk.lemacdatalab.data.security.KeystoreCifrador
import com.losk.lemacdatalab.model.*
import com.losk.lemacdatalab.notifications.ReminderScheduler
import com.losk.lemacdatalab.session.SesionInactividad
import com.losk.lemacdatalab.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Estado global que la interfaz observa (StateFlow). */
data class AppState(
    val cargando: Boolean = true, val cuenta: Cuenta? = null,
    val consentimiento: Consentimiento? = null,
    val registros: List<Registro> = emptyList(), val objetivos: List<Objetivo> = emptyList(),
    val recursos: List<Recurso> = emptyList(), val recordatorio: Recordatorio = Recordatorio(),
    val versiones: Map<String, List<VersionRegistro>> = emptyMap(),
    val apiUrl: String = URL_API_POR_DEFECTO, val conectado: Boolean = false,
    val sincronizando: Boolean = false, val mensajeSync: String = "API de prueba sin vincular",
    val ultimaSync: Long = 0,
    /** Mensaje para la pantalla de ingreso, p. ej. «Tu sesión se cerró por inactividad». */
    val mensajeSesion: String? = null
) {
    val pendientes: Int get() = registros.count { it.pendiente } + objetivos.count { it.pendiente } +
        if (cuenta?.administrador == true) recursos.count { it.pendiente } else 0

    /** Registros visibles (los eliminados no se muestran ni cuentan en resúmenes). */
    val registrosVisibles: List<Registro> get() = registros.filterNot { it.eliminado }
}

const val URL_API_POR_DEFECTO = "http://10.0.2.2:8080"

/**
 * Repository: única puerta de acceso a los datos para los ViewModel.
 * Decide si los datos vienen de Room (LemacDatabase) o de la API (ApiClient / Retrofit).
 */
class LemacRepository private constructor(private val context: Context) {
    private val db = LemacDatabase(context)
    private val cifrador: Cifrador = KeystoreCifrador()
    private val prefs = context.getSharedPreferences("lemac_preferences", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(AppState())
    val state = mutableState.asStateFlow()
    private val syncMutex = Mutex()
    private val sessionMutex = Mutex()

    private fun owner() = mutableState.value.cuenta ?: error("Inicia sesión para continuar.")
    private fun key(suffix: String, id: String = owner().id) = "$id.$suffix"

    // ---- Token de la API: se guarda cifrado con el Android Keystore ----
    private fun leerToken(cuentaId: String): String? =
        prefs.getString(key("token", cuentaId), null)?.let(cifrador::descifrar)?.takeIf { it.isNotBlank() }

    private fun guardarToken(cuentaId: String, token: String) =
        prefs.edit().putString(key("token", cuentaId), cifrador.cifrar(token)).apply()

    private fun borrarToken(cuentaId: String) = prefs.edit().remove(key("token", cuentaId)).apply()

    suspend fun cargar() = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            if (!mutableState.value.cargando) return@withLock
            var account = prefs.getString(PREF_SESION, null)?.let(db::cuenta)
            var mensaje: String? = null
            // Si la app estuvo cerrada más de 5 minutos, la sesión ya venció: se pide reingresar.
            val ultima = prefs.getLong(PREF_ULTIMA_ACTIVIDAD, 0L)
            val sesion = SesionInactividad().apply { registrarActividad(ultima) }
            if (account != null && sesion.vencida(System.currentTimeMillis())) {
                borrarToken(account.id)
                prefs.edit().remove(PREF_SESION).apply()
                account = null
                mensaje = MENSAJE_INACTIVIDAD
            }
            // El consentimiento se carga junto con la cuenta para no mostrar un instante la pantalla de consentimiento.
            mutableState.value = AppState(cargando = false, cuenta = account, mensajeSesion = mensaje,
                consentimiento = account?.let { db.consentimiento(it.id) })
            refrescar()
            if (account != null) SyncScheduler.programar(context, account.id)
        }
    }

    @Synchronized private fun refrescar() {
        val s = mutableState.value
        val c = s.cuenta ?: return
        mutableState.value = s.copy(
            consentimiento = db.consentimiento(c.id),
            registros = db.registros(c.id), objetivos = db.objetivos(c.id), recursos = db.recursos(),
            versiones = db.versiones(c.id),
            recordatorio = ReminderScheduler.leer(context, c.id),
            apiUrl = prefs.getString(key("url", c.id), URL_API_POR_DEFECTO)!!,
            conectado = leerToken(c.id) != null,
            ultimaSync = prefs.getLong(key("lastSync", c.id), 0)
        )
    }

    /** MainActivity lo llama al pasar a segundo plano para saber, al volver, cuánto tiempo pasó. */
    fun registrarActividad(ahora: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(PREF_ULTIMA_ACTIVIDAD, ahora).apply()
    }

    suspend fun ingresar(alias: String, password: String, registrar: Boolean) = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            val error = Validaciones.credenciales(alias, password)
            require(error == null) { error!! }
            val c = if (registrar) db.registrar(alias, password) else db.autenticar(alias, password)
            prefs.edit()
                .putString(PREF_SESION, c.id)
                .putString(ReminderScheduler.PREF_DUENO, c.id)
                .putLong(PREF_ULTIMA_ACTIVIDAD, System.currentTimeMillis())
                .apply()
            mutableState.value = AppState(cargando = false, cuenta = c, consentimiento = db.consentimiento(c.id))
            refrescar()
            ReminderScheduler.restaurar(context)
        }
        // Si la cuenta ya tenía la API vinculada, se vuelve a pedir el token sin molestar al usuario.
        reconectarApiSilencioso(password)
        mutableState.value.cuenta?.let { SyncScheduler.programar(context, it.id) }
    }

    private fun reconectarApiSilencioso(password: String) {
        val c = mutableState.value.cuenta ?: return
        val url = prefs.getString(key("url", c.id), null) ?: return
        try {
            val body = JSONObject().put("alias", c.alias).put("password", password)
            val response = ApiClient(url).request("/auth/login", body)
            guardarToken(c.id, response.getString("token"))
            refrescar()
        } catch (e: Exception) {
            // Sin conexión: los registros quedan pendientes y se sincronizan al volver a vincular.
        }
    }

    /**
     * Cierra la sesión. El token se borra siempre (contraparte 2.2).
     * @param porInactividad true = cierre automático: se conservan los recordatorios configurados.
     */
    suspend fun salir(porInactividad: Boolean = false) = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            val c = mutableState.value.cuenta ?: return@withLock
            SyncScheduler.cancelar(context, c.id)
            borrarToken(c.id)
            val editor = prefs.edit().remove(PREF_SESION)
            if (!porInactividad) {
                ReminderScheduler.cancelar(context)
                editor.remove(ReminderScheduler.PREF_DUENO)
            }
            editor.apply()
            mutableState.value = AppState(cargando = false, mensajeSesion = if (porInactividad) MENSAJE_INACTIVIDAD else null)
        }
    }

    suspend fun aceptarConsentimiento() = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            db.aceptarConsentimiento(owner().id, TextoConsentimiento.VERSION)
            refrescar()
        }
    }

    suspend fun guardar(r: Registro) = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            val c = owner()
            require(db.consentimiento(c.id) != null) { "Debes aceptar el consentimiento informado antes de registrar." }
            db.guardarRegistro(c.id, r)
            refrescar()
            SyncScheduler.encolar(context, c.id)
        }
    }

    suspend fun guardar(o: Objetivo) = withContext(Dispatchers.IO) {
        sessionMutex.withLock { val c = owner(); db.guardarObjetivo(c.id, o); refrescar(); SyncScheduler.encolar(context, c.id) }
    }

    suspend fun guardar(r: Recurso) = withContext(Dispatchers.IO) {
        sessionMutex.withLock { val c = owner(); db.guardarRecurso(c, r); refrescar(); SyncScheduler.encolar(context, c.id) }
    }

    suspend fun recordatorio(r: Recordatorio) = withContext(Dispatchers.IO) {
        require(r.hora in 0..23 && r.minuto in 0..59 && r.frecuencia in listOf("Diario", "Lunes a viernes", "Semanal")) { "Revisa el horario y la frecuencia." }
        sessionMutex.withLock { ReminderScheduler.guardar(context, owner().id, r); refrescar() }
    }

    /** GET /catalogo con Retrofit. Lanza una excepción si no hay conexión: el ViewModel la convierte en estado Error. */
    suspend fun catalogoRemoto(): List<Recurso> = withContext(Dispatchers.IO) {
        val url = mutableState.value.apiUrl
        val api = RetrofitClient.crear(url)
        api.obtenerCatalogo().mapNotNull { it.aDominio() }
    }

    suspend fun conectar(url: String, password: String) = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            val c = owner()
            db.autenticar(c.alias, password)
            val api = ApiClient(url.trim())
            val body = JSONObject().put("alias", c.alias).put("password", password)
            val response = try { api.request("/auth/login", body) } catch (e: ApiException) {
                if (e.status != 404) throw e
                api.request("/auth/register", body)
            }
            require(response.getBoolean("admin") == c.administrador) { "El rol de esta cuenta no coincide con el servidor de prueba." }
            val token = response.getString("token")
            prefs.edit().putString(key("url", c.id), url.trim().trimEnd('/')).apply()
            guardarToken(c.id, token)
            // Se informa al servidor de prueba la versión del consentimiento aceptada (si falla, no bloquea).
            db.consentimiento(c.id)?.let { consentimiento ->
                try {
                    api.request("/consentimiento", JSONObject().put("version", consentimiento.version).put("fecha", consentimiento.fechaAceptacion), token)
                } catch (e: Exception) { }
            }
            refrescar()
            SyncScheduler.programar(context, c.id)
        }
        sincronizar()
    }

    suspend fun sincronizar(usuarioEsperado: String? = null): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val c = mutableState.value.cuenta ?: return@withLock true
            if (usuarioEsperado != null && c.id != usuarioEsperado) return@withLock true
            val url = prefs.getString(key("url", c.id), null)
            val token = leerToken(c.id)
            if (url == null || token == null) return@withLock true
            val dispositivo = prefs.getString("deviceId", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("deviceId", it).apply() }
            mutableState.value = mutableState.value.copy(sincronizando = true, mensajeSync = "Sincronizando…")
            try {
                val todosObjetivos = db.objetivos(c.id)
                val objetivos = todosObjetivos.filter { it.pendiente }.take(500)
                val idsEnviados = objetivos.map { it.id }.toSet()
                val objetivosDiferidos = todosObjetivos.filter { it.pendiente && it.id !in idsEnviados }.map { it.id }.toSet()
                val registros = db.registros(c.id).filter { it.pendiente && it.objetivoId !in objetivosDiferidos }.take(500)
                val recursos = if (c.administrador) db.recursos().filter { it.pendiente }.take(500) else emptyList()
                fun mutation(j: JSONObject, revision: Int) = j.put("mutationId", "$dispositivo:${j.getString("id")}:$revision")
                val body = JSONObject()
                    .put("registros", JSONArray(registros.map { mutation(it.json(), it.revision) }))
                    .put("objetivos", JSONArray(objetivos.map { mutation(it.json(), it.revision) }))
                    .put("recursos", JSONArray(recursos.map { mutation(it.json(), it.revision) }))
                val response = ApiClient(url).request("/sync", body, token)
                sessionMutex.withLock {
                    if (mutableState.value.cuenta?.id == c.id) {
                        db.aplicarSincronizacion(c.id, response, mapOf(
                            "registros" to registros.associate { it.id to it.revision },
                            "objetivos" to objetivos.associate { it.id to it.revision },
                            "recursos" to recursos.associate { it.id to it.revision }
                        ))
                        prefs.edit().putLong(key("lastSync", c.id), System.currentTimeMillis()).apply()
                        mutableState.value = mutableState.value.copy(sincronizando = false, mensajeSync = "Sincronización completada")
                        refrescar()
                        if (mutableState.value.pendientes > 0) SyncScheduler.encolar(context, c.id)
                    }
                }
                true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (mutableState.value.cuenta?.id == c.id) {
                    val authError = e is ApiException && e.status == 401
                    if (authError) borrarToken(c.id)
                    mutableState.value = mutableState.value.copy(sincronizando = false, mensajeSync =
                        if (authError) "Vuelve a vincular la API: la sesión del servidor venció."
                        else if (e is ApiException) "La API rechazó la sincronización: ${e.message}. Tus cambios siguen guardados."
                        else "Sin conexión con la API. Tus cambios siguen guardados en el dispositivo.")
                    refrescar()
                }
                false
            }
        }
    }

    companion object {
        private const val PREF_SESION = "currentUser"
        private const val PREF_ULTIMA_ACTIVIDAD = "ultimaActividad"
        const val MENSAJE_INACTIVIDAD = "Tu sesión se cerró después de 5 minutos sin uso. Vuelve a ingresar."

        @Volatile private var instance: LemacRepository? = null
        fun get(context: Context): LemacRepository = instance ?: synchronized(this) {
            instance ?: LemacRepository(context.applicationContext).also { instance = it }
        }
    }
}
