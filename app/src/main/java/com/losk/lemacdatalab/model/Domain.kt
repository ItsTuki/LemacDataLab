package com.losk.lemacdatalab.model

import java.util.UUID

/**
 * Modelo de dominio de la app (los mismos datos del Modelo Relacional).
 * Son clases Kotlin "puras": no dependen de Android, por eso se pueden probar con JUnit.
 */

enum class Ambito(val titulo: String, val descripcion: String) {
    NEURODESARROLLO("Neurodesarrollo", "Rutinas, tareas y autorregulación"),
    DBT("Habilidades DBT", "Práctica y utilidad percibida"),
    ANIMO("Estado de ánimo", "Depresión, elevación, sueño y contexto"),
    ADICCIONES("Adicciones", "Impulsos y objetivo personal de prueba")
}

enum class TipoRecurso(val titulo: String) {
    TEXTO("Texto educativo"), EJERCICIO("Ejercicio"), HABILIDAD("Habilidad DBT"),
    ESTRATEGIA("Estrategia de autorregulación"), ACCION("Acción protectora"), PARAMETRO("Parámetro de catálogo")
}

data class Cuenta(val id: String, val alias: String, val administrador: Boolean = false)

/**
 * Un registro de autorreporte. Hay como máximo UNO por persona, día y ámbito (regla de la contraparte 1.1).
 *
 * - intensidad: escala común 0 a 4 (ver [Escala]). En Ánimo representa la DEPRESIÓN.
 * - elevacion:  solo Ánimo, escala 0 a 4. Se registra separada de la depresión (no se combinan).
 * - resultado:  Neurodesarrollo/DBT = utilidad 1 a 5; Adicciones = estado del objetivo (ver [EstadoObjetivo]).
 * - modificado: fecha de la última modificación. En un conflicto de sincronización gana la más reciente.
 * - editado:    true si el registro se corrigió alguna vez (se muestra la marca «editado»).
 */
data class Registro(
    val id: String = UUID.randomUUID().toString(),
    val usuarioId: String,
    val ambito: Ambito,
    val fecha: Long = System.currentTimeMillis(),
    val intensidad: Int = Escala.SIN_SELECCION,
    val elevacion: Int = Escala.SIN_SELECCION,
    val horasSueno: Int? = null,
    val altoRiesgo: Boolean = false,
    val categoria: String = "",
    val contexto: String = "",
    val estrategia: String = "",
    val resultado: Int = 0,
    val nota: String = "",
    val objetivoId: String? = null,
    val modificado: Long = System.currentTimeMillis(),
    val editado: Boolean = false,
    val revision: Int = 1,
    val pendiente: Boolean = true,
    val eliminado: Boolean = false
)

/** Versión anterior de un registro (se guarda al corregirlo: «nada se pierde sin rastro»). */
data class VersionRegistro(val fechaVersion: Long, val registro: Registro)

/**
 * Objetivo personal de prueba. Viene PREDEFINIDO en el perfil (como lo definiría el profesional tratante).
 * El usuario solo marca, en cada registro de Adicciones, si lo cumplió.
 */
data class Objetivo(
    val id: String = UUID.randomUUID().toString(), val usuarioId: String,
    val descripcion: String, val meta: Int = 7, val estado: String = "En curso",
    val fecha: Long = System.currentTimeMillis(), val revision: Int = 1,
    val pendiente: Boolean = true, val eliminado: Boolean = false
) {
    /** Cuántos registros de Adicciones propios marcaron este objetivo como «Cumplido». */
    fun progreso(registros: List<Registro>) = registros.count {
        !it.eliminado && it.usuarioId == usuarioId && it.ambito == Ambito.ADICCIONES &&
            it.objetivoId == id && it.resultado == EstadoObjetivo.CUMPLIDO.valor
    }
}

/** Estado del objetivo que el usuario marca en el registro diario de Adicciones. */
enum class EstadoObjetivo(val valor: Int, val titulo: String) {
    CUMPLIDO(1, "Cumplido"),
    PARCIAL(2, "Parcialmente cumplido"),
    NO_CUMPLIDO(3, "No cumplido");

    companion object {
        fun desde(valor: Int): EstadoObjetivo? = entries.firstOrNull { it.valor == valor }
    }
}

data class Recurso(
    val id: String = UUID.randomUUID().toString(), val ambito: Ambito,
    val tipo: TipoRecurso, val titulo: String, val contenido: String,
    val revision: Int = 1, val pendiente: Boolean = true, val eliminado: Boolean = false
)

data class Recordatorio(
    val activo: Boolean = false, val hora: Int = 20, val minuto: Int = 0,
    val frecuencia: String = "Diario", val ambito: Ambito? = null
)
