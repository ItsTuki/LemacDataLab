package com.losk.lemacdatalab.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

/**
 * DAO = Data Access Object: aquí están las operaciones CRUD sobre cada tabla.
 * Estas funciones son bloqueantes: el Repository las llama siempre dentro de withContext(Dispatchers.IO).
 */
@Dao
interface CuentaDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertar(cuenta: CuentaEntity)

    @Query("SELECT * FROM cuentas WHERE alias = :alias LIMIT 1")
    fun buscarPorAlias(alias: String): CuentaEntity?

    @Query("SELECT * FROM cuentas WHERE id = :id LIMIT 1")
    fun buscarPorId(id: String): CuentaEntity?

    @Query("SELECT COUNT(*) FROM cuentas")
    fun contar(): Int
}

/** CRUD de registros: Create (insertar) → Read (listar/buscar) → Update (actualizar) → Delete (marcarEliminado). */
@Dao
interface RegistroDao {
    /** Create. También la usa la sincronización para guardar lo que devuelve la API. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertar(registro: RegistroEntity)

    /** Read: todos los registros de la cuenta (incluye eliminados, para poder sincronizar el borrado). */
    @Query("SELECT * FROM registros WHERE owner = :owner ORDER BY fecha DESC")
    fun listar(owner: String): List<RegistroEntity>

    /** Read por ID (no por posición en la lista). */
    @Query("SELECT * FROM registros WHERE id = :id AND owner = :owner LIMIT 1")
    fun buscar(id: String, owner: String): RegistroEntity?

    /** Update. */
    @Update
    fun actualizar(registro: RegistroEntity)

    /**
     * Delete lógico: el registro deja de verse y de contar en resúmenes y gráficos, pero la fila queda
     * para poder informar el borrado a la API y conservar la trazabilidad (contraparte 4.3).
     */
    @Query("UPDATE registros SET eliminado = 1, pending = 1, modificado = :fecha, revision = revision + 1 WHERE id = :id AND owner = :owner")
    fun marcarEliminado(id: String, owner: String, fecha: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM registros WHERE id = :id AND owner != :owner)")
    fun existeDeOtro(id: String, owner: String): Boolean
}

@Dao
interface RegistroVersionDao {
    @Insert
    fun insertar(version: RegistroVersionEntity)

    @Query("SELECT * FROM registro_versiones WHERE owner = :owner ORDER BY fechaVersion DESC")
    fun listar(owner: String): List<RegistroVersionEntity>

    @Query("SELECT * FROM registro_versiones WHERE registroId = :registroId AND owner = :owner ORDER BY fechaVersion DESC")
    fun deRegistro(registroId: String, owner: String): List<RegistroVersionEntity>
}

@Dao
interface ConsentimientoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun guardar(consentimiento: ConsentimientoEntity)

    @Query("SELECT * FROM consentimientos WHERE owner = :owner LIMIT 1")
    fun buscar(owner: String): ConsentimientoEntity?
}

@Dao
interface ObjetivoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun guardar(objetivo: ObjetivoEntity)

    @Query("SELECT * FROM objetivos WHERE owner = :owner")
    fun listar(owner: String): List<ObjetivoEntity>

    @Query("SELECT * FROM objetivos WHERE id = :id AND owner = :owner LIMIT 1")
    fun buscar(id: String, owner: String): ObjetivoEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM objetivos WHERE id = :id AND owner != :owner)")
    fun existeDeOtro(id: String, owner: String): Boolean
}

@Dao
interface RecursoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun guardar(recurso: RecursoEntity)

    @Query("SELECT * FROM recursos WHERE owner = :owner")
    fun listar(owner: String): List<RecursoEntity>

    @Query("SELECT * FROM recursos WHERE id = :id AND owner = :owner LIMIT 1")
    fun buscar(id: String, owner: String): RecursoEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM recursos WHERE id = :id AND owner != :owner)")
    fun existeDeOtro(id: String, owner: String): Boolean
}
