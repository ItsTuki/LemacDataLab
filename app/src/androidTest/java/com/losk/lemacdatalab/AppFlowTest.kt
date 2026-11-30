package com.losk.lemacdatalab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.losk.lemacdatalab.data.LemacRepository
import com.losk.lemacdatalab.model.Ambito
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

/** Prueba de interfaz del flujo «Registro de hoy»: omitir pasos, guardar Ánimo y comprobar persistencia. */
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var repo: LemacRepository

    @Before fun setup() = runBlocking {
        repo = LemacRepository.get(rule.activity)
        repo.cargar()
        repo.ingresar("ui_${java.util.UUID.randomUUID().toString().take(8)}", "Password123", true)
        repo.aceptarConsentimiento()
    }

    @After fun restoreDemo() = runBlocking { repo.ingresar("demo", "Demo12345!", false) }

    private fun elegir(escala: String, valor: String) {
        rule.onNode(hasText(valor) and hasAnyAncestor(hasTestTag(escala)), useUnmergedTree = true).performScrollTo().performClick()
    }

    @Test fun registroDeHoyGuardaAnimoYPersiste() {
        rule.onNodeWithTag("registroHoy").performClick()
        rule.onNodeWithTag("omitirPaso").performClick()          // 1 Neurodesarrollo
        rule.onNodeWithTag("omitirPaso").performClick()          // 2 DBT
        rule.onNodeWithTag("select-Cómo describes tu ánimo").performClick()   // 3 Ánimo
        rule.onNodeWithText("Neutral").performClick()
        elegir("escalaDepresion", "2")
        elegir("escalaElevacion", "1")
        rule.onNodeWithTag("contexto").performScrollTo().performTextInput("Contexto ficticio")
        rule.onNodeWithTag("nota").performScrollTo().performTextInput("Nota de prueba UI")
        rule.onNodeWithTag("guardarRegistro").performClick()
        rule.waitUntil(15_000) { repo.state.value.registrosVisibles.any { it.nota == "Nota de prueba UI" } }
        rule.onNodeWithTag("omitirPaso").performClick()          // 4 Adicciones
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("registroHoy").fetchSemanticsNodes().isNotEmpty() }

        // Persistencia: se recrea la actividad y el registro sigue en Room.
        rule.activityRule.scenario.recreate()
        val guardado = repo.state.value.registrosVisibles.single()
        assertEquals(Ambito.ANIMO, guardado.ambito)
        assertEquals(2, guardado.intensidad)
        assertEquals(1, guardado.elevacion)
    }
}
