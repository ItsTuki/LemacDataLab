package com.losk.lemacdatalab.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Escala común OBLIGATORIA de 0 a 4 (respuesta de la contraparte 3.2), igual que en la Carta de Ánimo.
 * La interfaz siempre muestra el número y la etiqueta.
 */
object Escala {
    const val MINIMO = 0
    const val MAXIMO = 4
    /** Valor que indica "todavía no se eligió nada". No es lo mismo que 0 (= sin síntomas). */
    const val SIN_SELECCION = -1
    /** 4 = severa: valor crítico (contraparte 3.3). */
    const val CRITICO = 4

    val etiquetas = listOf("Sin síntomas", "Leve", "Moderada", "Marcada", "Severa")

    fun esValido(valor: Int) = valor in MINIMO..MAXIMO

    /** Ej.: 2 → "2 · Moderada". */
    fun texto(valor: Int): String = if (esValido(valor)) "$valor · ${etiquetas[valor]}" else "Sin dato"
}

/** Opción obligatoria de los catálogos cerrados (contraparte 4.1). */
object Catalogo {
    const val OTRO = "Otro (especificar)"
    private const val PREFIJO_OTRO = "Otro: "

    /** Combina la opción elegida con el texto escrito: "Otro (especificar)" + "Caminar" → "Otro: Caminar". */
    fun valorFinal(seleccion: String, textoOtro: String): String =
        if (seleccion == OTRO) PREFIJO_OTRO + textoOtro.trim() else seleccion

    fun esOtro(valor: String) = valor.startsWith(PREFIJO_OTRO)

    /** "Otro: " sin texto = el usuario eligió «Otro» pero no especificó. */
    fun otroSinEspecificar(valor: String) = esOtro(valor) && valor.removePrefix(PREFIJO_OTRO).isBlank()

    /** Para volver a mostrar un valor guardado en el formulario: "Otro: Caminar" → ("Otro (especificar)", "Caminar"). */
    fun separar(valor: String): Pair<String, String> =
        if (esOtro(valor)) OTRO to valor.removePrefix(PREFIJO_OTRO) else valor to ""
}

object Reglas {
    /** Horas de sueño bajo las cuales el registro de Ánimo se considera crítico (criterio de la Carta de Ánimo). */
    const val SUENO_CRITICO = 3

    /**
     * ¿El registro tiene un valor crítico? (contraparte 3.3)
     * - 4 (severa) en craving (Adicciones) o en intensidad emocional (DBT y Ánimo).
     * - En Ánimo, además: elevación 4, marcar alto riesgo / síntomas psicóticos, o dormir menos de 3 horas.
     * Si es crítico, el registro SE GUARDA igual y se muestra un aviso de apoyo dentro de la app.
     */
    fun esCritico(r: Registro): Boolean {
        if (r.eliminado) return false
        val intensidadSevera = r.intensidad == Escala.CRITICO
        return when (r.ambito) {
            Ambito.ADICCIONES, Ambito.DBT -> intensidadSevera
            Ambito.ANIMO -> intensidadSevera ||
                r.elevacion == Escala.CRITICO ||
                r.altoRiesgo ||
                (r.horasSueno != null && r.horasSueno < SUENO_CRITICO)
            Ambito.NEURODESARROLLO -> false
        }
    }

    fun dia(fecha: Long, zona: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(fecha).atZone(zona).toLocalDate()

    /**
     * Busca el registro (no eliminado) del mismo día y ámbito. Sirve para cumplir
     * «un solo registro por persona, día y ámbito»: si ya existe, se edita en vez de crear otro.
     */
    fun registroDelDia(registros: List<Registro>, ambito: Ambito, fecha: Long, zona: ZoneId = ZoneId.systemDefault()): Registro? {
        val buscado = dia(fecha, zona)
        return registros.firstOrNull { !it.eliminado && it.ambito == ambito && dia(it.fecha, zona) == buscado }
    }
}

/**
 * Datos para los gráficos de «Mi evolución» (contraparte 5.1).
 * Un día SIN registro devuelve null: nunca se muestra como 0 = «sin síntomas».
 */
object Evolucion {
    /** Lista de [dias] valores, del más antiguo al de [hoy]. null = ese día no hay registro. */
    fun serieDiaria(
        registros: List<Registro>, ambito: Ambito, dias: Int, hoy: LocalDate,
        zona: ZoneId = ZoneId.systemDefault(), valor: (Registro) -> Int = { it.intensidad }
    ): List<Int?> {
        val porDia = registros
            .filter { !it.eliminado && it.ambito == ambito }
            .associateBy { Reglas.dia(it.fecha, zona) }
        return (dias - 1 downTo 0).map { atras ->
            val registro = porDia[hoy.minusDays(atras.toLong())]
            registro?.let(valor)?.takeIf { Escala.esValido(it) }
        }
    }

    /** Ánimo: depresión hacia abajo (−4..0) y elevación hacia arriba (0..+4), como dos líneas separadas. */
    fun serieAnimo(registros: List<Registro>, dias: Int, hoy: LocalDate, zona: ZoneId = ZoneId.systemDefault()): Pair<List<Int?>, List<Int?>> {
        val depresion = serieDiaria(registros, Ambito.ANIMO, dias, hoy, zona) { it.intensidad }.map { it?.let { v -> -v } }
        val elevacion = serieDiaria(registros, Ambito.ANIMO, dias, hoy, zona) { it.elevacion }
        return depresion to elevacion
    }

    /** Días del período que tienen al menos un registro del ámbito. */
    fun diasConRegistro(serie: List<Int?>) = serie.count { it != null }
}

fun filtrarRegistros(registros: List<Registro>, ambito: Ambito?, desde: LocalDate?, hasta: LocalDate?): List<Registro> =
    registros.filter {
        val dia = Reglas.dia(it.fecha)
        !it.eliminado && (ambito == null || it.ambito == ambito) &&
            (desde == null || !dia.isBefore(desde)) && (hasta == null || !dia.isAfter(hasta))
    }.sortedByDescending { it.fecha }
