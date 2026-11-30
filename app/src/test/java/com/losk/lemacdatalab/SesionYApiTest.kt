package com.losk.lemacdatalab

import com.losk.lemacdatalab.data.remote.RecursoDto
import com.losk.lemacdatalab.data.remote.aDominio
import com.losk.lemacdatalab.model.Ambito
import com.losk.lemacdatalab.model.TipoRecurso
import com.losk.lemacdatalab.session.SesionInactividad
import org.junit.Assert.*
import org.junit.Test

/** Pruebas del cierre de sesión por inactividad y del procesamiento del JSON recibido desde la API. */
class SesionYApiTest {

    @Test fun sesionVenceALosCincoMinutos() {
        val sesion = SesionInactividad()
        val inicio = 1_000_000L
        sesion.registrarActividad(inicio)
        assertFalse(sesion.vencida(inicio + 4 * 60 * 1000))       // 4 minutos: sigue activa
        assertFalse(sesion.vencida(inicio + 5 * 60 * 1000 - 1))   // borde: 1 ms antes de los 5 minutos
        assertTrue(sesion.vencida(inicio + 5 * 60 * 1000))        // 5 minutos: vence
    }

    @Test fun tocarLaPantallaReiniciaElConteo() {
        val sesion = SesionInactividad()
        sesion.registrarActividad(0L + 1)
        sesion.registrarActividad(4 * 60 * 1000L)
        assertFalse(sesion.vencida(8 * 60 * 1000L))
    }

    @Test fun recursoDeLaApiSeConvierteEnModelo() {
        val dto = RecursoDto(id = "dbt-atencion", ambito = "DBT", tipo = "HABILIDAD", titulo = "Atención plena", contenido = "Texto de prueba")
        val recurso = dto.aDominio()
        assertNotNull(recurso)
        assertEquals(Ambito.DBT, recurso!!.ambito)
        assertEquals(TipoRecurso.HABILIDAD, recurso.tipo)
        assertFalse(recurso.pendiente)
    }

    @Test fun datoInvalidoDeLaApiSeDescartaSinRomperLaApp() {
        assertNull(RecursoDto("x", "DEPORTES", "TEXTO", "Título", "Contenido").aDominio())   // ámbito desconocido
        assertNull(RecursoDto("x", "DBT", "HABILIDAD", null, "Contenido").aDominio())        // falta el título
    }
}
