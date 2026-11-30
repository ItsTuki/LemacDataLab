package com.losk.lemacdatalab

import com.losk.lemacdatalab.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pruebas de las reglas definidas por la contraparte (Lemac DataLab).
 * Estructura de cada prueba: entrada conocida → ejecución de la función → resultado esperado → assert.
 */
class ReglasContraparteTest {
    private val zona: ZoneId = ZoneId.of("America/Santiago")

    private fun animo(depresion: Int, elevacion: Int, sueno: Int? = 7, riesgo: Boolean = false) = Registro(
        usuarioId = "a", ambito = Ambito.ANIMO, intensidad = depresion, elevacion = elevacion,
        horasSueno = sueno, altoRiesgo = riesgo, categoria = "Neutral", contexto = "Casa"
    )

    private fun milis(dia: LocalDate, hora: Int = 12) = dia.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    // ---- Escala común 0 a 4 (contraparte 3.2) ----

    @Test fun escalaAceptaDeCeroACuatro() {
        // Bordes válidos: 0 (sin síntomas) y 4 (severa).
        assertTrue(Escala.esValido(0))
        assertTrue(Escala.esValido(4))
        // Bordes inválidos: fuera de la escala o sin seleccionar.
        assertFalse(Escala.esValido(5))
        assertFalse(Escala.esValido(Escala.SIN_SELECCION))
        assertEquals("2 · Moderada", Escala.texto(2))
    }

    @Test fun ceroEsUnValorValidoYNoUnCampoVacio() {
        // Esta prueba detecta el error de la regla antigua (ver docs/PRUEBAS.md):
        // con «intensidad !in 1..5», un 0 = «sin síntomas» se rechazaba como si el campo estuviera vacío.
        // Para demostrarlo en clase: vuelve a poner esa regla en Validaciones.kt y ejecuta → falla.
        val sinSintomas = animo(depresion = 0, elevacion = 0)
        assertTrue(Validaciones.registroCampos(sinSintomas).isEmpty())
    }

    @Test fun animoExigeDepresionYElevacionPorSeparado() {
        val sinElevacion = animo(depresion = 2, elevacion = Escala.SIN_SELECCION)
        assertEquals(setOf("elevacion"), Validaciones.registroCampos(sinElevacion).keys)
        val suenoImposible = animo(depresion = 2, elevacion = 1, sueno = 30)
        assertEquals(setOf("horasSueno"), Validaciones.registroCampos(suenoImposible).keys)
    }

    // ---- Valores críticos (contraparte 3.3) ----

    @Test fun cravingSeveroEsCritico() {
        val craving = Registro(usuarioId = "a", ambito = Ambito.ADICCIONES, intensidad = 4)
        assertTrue(Reglas.esCritico(craving))
        assertFalse(Reglas.esCritico(craving.copy(intensidad = 3)))
    }

    @Test fun animoEsCriticoPorSuenoRiesgoOElevacion() {
        assertFalse(Reglas.esCritico(animo(depresion = 2, elevacion = 1)))
        assertTrue(Reglas.esCritico(animo(depresion = 2, elevacion = 1, sueno = 2)))       // durmió menos de 3 horas
        assertFalse(Reglas.esCritico(animo(depresion = 2, elevacion = 1, sueno = 3)))      // borde: 3 horas no es crítico
        assertTrue(Reglas.esCritico(animo(depresion = 0, elevacion = 0, riesgo = true)))   // marcó alto riesgo
        assertTrue(Reglas.esCritico(animo(depresion = 0, elevacion = 4)))                 // elevación severa
    }

    @Test fun neurodesarrolloNoGeneraAvisoCritico() {
        val registro = Registro(usuarioId = "a", ambito = Ambito.NEURODESARROLLO, intensidad = 4)
        assertFalse(Reglas.esCritico(registro))
    }

    // ---- Un registro por persona, día y ámbito (contraparte 1.1) ----

    @Test fun encuentraElRegistroDelMismoDiaYAmbito() {
        val hoy = LocalDate.of(2026, 11, 20)
        val manana = animo(1, 1).copy(id = "manana", fecha = milis(hoy, 9))
        val ayer = animo(1, 1).copy(id = "ayer", fecha = milis(hoy.minusDays(1)))
        val borrado = animo(1, 1).copy(id = "borrado", fecha = milis(hoy, 10), eliminado = true)
        val registros = listOf(ayer, borrado, manana)
        assertEquals("manana", Reglas.registroDelDia(registros, Ambito.ANIMO, milis(hoy, 21), zona)?.id)
        assertNull(Reglas.registroDelDia(registros, Ambito.DBT, milis(hoy, 21), zona))
    }

    // ---- «Mi evolución» (contraparte 5.1) ----

    @Test fun diaSinRegistroNoSeMuestraComoSinSintomas() {
        val hoy = LocalDate.of(2026, 11, 20)
        val registros = listOf(
            animo(3, 1).copy(fecha = milis(hoy)),
            animo(0, 0).copy(fecha = milis(hoy.minusDays(2)))
        )
        val serie = Evolucion.serieDiaria(registros, Ambito.ANIMO, dias = 3, hoy = hoy, zona = zona)
        // hace 2 días = 0 (sin síntomas), ayer = null (sin registro), hoy = 3.
        assertEquals(listOf(0, null, 3), serie)
        assertEquals(2, Evolucion.diasConRegistro(serie))
    }

    @Test fun animoSeGraficaComoDosLineas() {
        val hoy = LocalDate.of(2026, 11, 20)
        val (depresion, elevacion) = Evolucion.serieAnimo(listOf(animo(3, 2).copy(fecha = milis(hoy))), dias = 1, hoy = hoy, zona = zona)
        assertEquals(listOf(-3), depresion)   // la depresión se dibuja hacia abajo
        assertEquals(listOf(2), elevacion)    // la elevación hacia arriba
    }
}
