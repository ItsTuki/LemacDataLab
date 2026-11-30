package com.losk.lemacdatalab.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.losk.lemacdatalab.model.TextoConsentimiento
import com.losk.lemacdatalab.ui.ErrorPanel

/**
 * Consentimiento informado (contraparte 2.1). Aparece después de iniciar sesión si la cuenta
 * todavía no lo aceptó: sin consentimiento aceptado no se puede registrar.
 */
@Composable
fun ConsentimientoScreen(busy: Boolean, error: String?, onAceptar: () -> Unit, onSalir: () -> Unit) {
    var leido by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Consentimiento informado", style = MaterialTheme.typography.headlineMedium)
        Text("Versión ${TextoConsentimiento.VERSION}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextoConsentimiento.puntos.forEach { punto ->
            Text("• $punto", style = MaterialTheme.typography.bodyMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = leido, onCheckedChange = { leido = it }, modifier = Modifier.testTag("consentimientoLeido"))
            Text("Leí y acepto estas condiciones para usar el MVP con datos ficticios.")
        }
        error?.let { ErrorPanel(it) }
        Button(
            onClick = onAceptar, enabled = leido && !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("aceptarConsentimiento")
        ) { Text("Aceptar y continuar") }
        TextButton(onClick = onSalir, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("No acepto · Cerrar sesión") }
    }
}

/** Texto del consentimiento para revisarlo desde «Mis datos». */
@Composable
fun ConsentimientoDialog(onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Consentimiento v${TextoConsentimiento.VERSION}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextoConsentimiento.puntos.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } }
    )
}
