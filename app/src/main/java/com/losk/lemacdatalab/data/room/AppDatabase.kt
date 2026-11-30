package com.losk.lemacdatalab.data.room

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Base de datos Room (SQLite). Une las entidades con sus DAO.
 * Versión 2: se agregaron campos de Ánimo, trazabilidad de ediciones y consentimiento.
 * Como el MVP usa solo datos sintéticos, al cambiar de versión se recrea la base (ver LemacDatabase).
 */
@Database(
    entities = [
        CuentaEntity::class, RegistroEntity::class, RegistroVersionEntity::class,
        ConsentimientoEntity::class, ObjetivoEntity::class, RecursoEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cuentaDao(): CuentaDao
    abstract fun registroDao(): RegistroDao
    abstract fun registroVersionDao(): RegistroVersionDao
    abstract fun consentimientoDao(): ConsentimientoDao
    abstract fun objetivoDao(): ObjetivoDao
    abstract fun recursoDao(): RecursoDao
}
