package com.losk.lemacdatalab.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.losk.lemacdatalab.model.Ambito
import com.losk.lemacdatalab.model.CatalogoInicial
import com.losk.lemacdatalab.model.Registro

/**
 * Aviso ante un valor crítico (contraparte 3.3). El registro YA se guardó y el aviso no bloquea la app.
 * Los botones solo ABREN el marcador del teléfono (ACTION_DIAL): la app no llama sola ni envía datos.
 */
@Composable
fun AlertaCriticaDialog(registro: Registro, onCerrar: () -> Unit) {
    val context = LocalContext.current

    fun abrirMarcador(numero: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(numero)))
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Dispositivo sin marcador (p. ej. una tablet): el número igual queda visible en el botón.
        }
    }

    val sugerencia = when (registro.ambito) {
        Ambito.ADICCIONES -> "Prueba una acción protectora: hacer una pausa, cambiar de lugar o escribirle a tu contacto de apoyo."
        else -> "Prueba una habilidad DBT de tolerancia al malestar: respira lento contando hasta cuatro, nombra cinco cosas que ves a tu alrededor o escríbele a alguien de confianza."
    }

    AlertDialog(
        onDismissRequest = onCerrar,
        modifier = Modifier.testTag("alertaCritica"),
        title = { Text("Gracias por registrarlo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Lo que sientes ahora es importante. Tu registro quedó guardado.")
                Text(sugerencia)
                Text(
                    "Esta app no es un servicio de urgencias y nadie revisa los registros en tiempo real. " +
                        "Si necesitas ayuda ahora, comunícate con alguien:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = { abrirMarcador("*4141") }, modifier = Modifier.fillMaxWidth()) {
                    Text("*4141 · Prevención del suicidio")
                }
                OutlinedButton(onClick = { abrirMarcador("6003607777") }, modifier = Modifier.fillMaxWidth()) {
                    Text("600 360 7777 · Salud Responde")
                }
                OutlinedButton(onClick = { abrirMarcador("131") }, modifier = Modifier.fillMaxWidth()) {
                    Text("131 · SAMU")
                }
                OutlinedButton(onClick = { abrirMarcador(CatalogoInicial.CONTACTO_APOYO_TELEFONO) }, modifier = Modifier.fillMaxWidth()) {
                    Text(CatalogoInicial.CONTACTO_APOYO_NOMBRE)
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Entendido") } }
    )
}
