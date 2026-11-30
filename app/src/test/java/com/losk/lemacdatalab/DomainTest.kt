package com.losk.lemacdatalab

import com.losk.lemacdatalab.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pruebas de validaciones del formulario y reglas de negocio generales.
 * Estructura de cada prueba: entrada conocida → ejecución de la función → resultado esperado → assert.
 */
class DomainTest {
    /** Registro válido de ejemplo para cada ámbito (datos ficticios). */
    private fun registro(ambito: Ambito = Ambito.ANIMO) = Registro(
        usuarioId = "a", ambito = ambito,
        intensidad = 3,
        elevacion = if (ambito == Ambito.ANIMO) 1 else Escala.SIN_SELECCION,
        categoria = "Prueba", contexto = "Contexto sintético",
        estrategia = if (ambito == Ambito.ANIMO) "" else "Habilidad",
        resultado = when (ambito) {
            Ambito.ANIMO -> 0
            Ambito.ADICCIONES -> EstadoObjetivo.CUMPLIDO.valor
            else -> 3
        }
    )

    @Test fun todosLosModulosValidanDatos() {
        // Caso válido: un registro completo de cada ámbito no tiene errores.
        Ambito.entries.forEach { assertNull(Validaciones.registro(registro(it))) }
        // Casos inválidos.
        assertNotNull(Validaciones.registro(registro().copy(intensidad = Escala.SIN_SELECCION)))
        assertNotNull(Validaciones.registro(registro().copy(contexto = " ")))
        assertNotNull(Validaciones.registro(registro(Ambito.DBT).copy(estrategia = "")))
        assertNotNull(Validaciones.registro(registro(Ambito.NEURODESARROLLO).copy(resultado = 0)))
        assertNotNull(Validaciones.registro(registro().copy(nota = "x".repeat(1001))))
    }

    @Test fun aliasNoSolicitaCorreoReal() {
        assertNull(Validaciones.credenciales("usuario_demo", "Password123"))
        assertNotNull(Validaciones.credenciales("real@email.com", "Password123"))
        assertNotNull(Validaciones.credenciales("demo", "short"))
    }

    @Test fun filtroIncluyeTodoElDiaFinalYExcluyeEliminados() {
        val date = LocalDate.of(2026, 10, 11)
        val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
        val a = registro().copy(id = "inicio", fecha = start)
        val b = registro().copy(id = "fin", fecha = end)
        val fuera = registro().copy(fecha = end + 1)
        val borrado = registro().copy(fecha = start, eliminado = true)
        val otro = registro(Ambito.DBT).copy(fecha = start)
        assertEquals(listOf(b, a), filtrarRegistros(listOf(a, b, fuera, borrado, otro), Ambito.ANIMO, date, date))
    }

    @Test fun progresoCuentaSoloObjetivosCumplidosPropios() {
        val objetivo = Objetivo(id = "g", usuarioId = "a", descripcion = "Prueba")
        val a = registro(Ambito.ADICCIONES).copy(objetivoId = "g", resultado = EstadoObjetivo.CUMPLIDO.valor)
        val registros = listOf(
            a,
            a.copy(eliminado = true),                              // eliminado: no cuenta
            a.copy(objetivoId = "otro"),                           // otro objetivo
            a.copy(resultado = EstadoObjetivo.PARCIAL.valor),      // parcial: no suma como cumplido
            a.copy(ambito = Ambito.DBT)                            // otro ámbito
        )
        assertEquals(1, objetivo.progreso(registros))
    }

    @Test fun catalogosRespetanElAmbito() {
        val recurso = Recurso(ambito = Ambito.DBT, tipo = TipoRecurso.HABILIDAD, titulo = "Prueba", contenido = "Contenido ficticio")
        assertNull(Validaciones.recurso(recurso))
        assertNotNull(Validaciones.recurso(recurso.copy(ambito = Ambito.ANIMO)))
        val parametro = CatalogoInicial.recursos.first { it.tipo == TipoRecurso.PARAMETRO }
        assertNull(Validaciones.recurso(parametro))
        assertNotNull(Validaciones.recurso(parametro.copy(contenido = "Bien\nBien")))
    }

    @Test fun catalogoBaseEstaBloqueado() {
        assertTrue(Validaciones.esCatalogoBase("dbt-atencion"))
        assertFalse(Validaciones.esCatalogoBase("recurso-nuevo-del-responsable"))
    }

    @Test fun validacionDevuelveUnMensajePorCampo() {
        val vacio = Registro(usuarioId = "a", ambito = Ambito.ADICCIONES)
        val errores = Validaciones.registroCampos(vacio)
        assertEquals(setOf("intensidad", "categoria", "contexto", "estrategia", "resultado"), errores.keys)
        assertTrue(Validaciones.registroCampos(registro(Ambito.DBT)).isEmpty())
        assertEquals(setOf("categoria"), Validaciones.registroCampos(registro().copy(categoria = " ")).keys)
        assertEquals(setOf("nota"), Validaciones.registroCampos(registro().copy(nota = "x".repeat(1001))).keys)
        assertEquals(setOf("fecha"), Validaciones.registroCampos(registro().copy(fecha = System.currentTimeMillis() + 3_600_000)).keys)
    }

    @Test fun opcionOtroDebeEspecificarse() {
        // Entrada: el usuario elige «Otro (especificar)» y no escribe nada.
        val sinTexto = registro(Ambito.ADICCIONES).copy(estrategia = Catalogo.valorFinal(Catalogo.OTRO, "  "))
        assertEquals(setOf("estrategia"), Validaciones.registroCampos(sinTexto).keys)
        // Entrada: elige «Otro» y escribe «Caminar» → se guarda "Otro: Caminar" y es válido.
        val conTexto = registro(Ambito.ADICCIONES).copy(estrategia = Catalogo.valorFinal(Catalogo.OTRO, "Caminar"))
        assertEquals("Otro: Caminar", conTexto.estrategia)
        assertTrue(Validaciones.registroCampos(conTexto).isEmpty())
        // Al corregir, el formulario vuelve a separar la opción y el texto.
        assertEquals(Catalogo.OTRO to "Caminar", Catalogo.separar(conTexto.estrategia))
    }
}
