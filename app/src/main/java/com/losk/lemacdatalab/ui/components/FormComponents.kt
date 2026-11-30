package com.losk.lemacdatalab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.losk.lemacdatalab.model.Catalogo
import com.losk.lemacdatalab.model.Escala
import com.losk.lemacdatalab.ui.SelectField

/** Mensaje de error bajo un campo. No ocupa espacio cuando no hay error. */
@Composable
fun MensajeError(texto: String?, modifier: Modifier = Modifier) {
    if (texto != null) Text(texto, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = modifier.padding(start = 4.dp, top = 2.dp))
}

/**
 * Aviso al inicio del formulario cuando hay campos por corregir.
 * La animación (aparece y se pliega) comunica el cambio de estado: formulario con errores ↔ formulario válido.
 */
@Composable
fun ResumenErrores(cantidad: Int, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = cantidad > 0,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    if (cantidad == 1) "Hay 1 campo por corregir." else "Hay $cantidad campos por corregir.",
                    color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.titleSmall
                )
                Text("Revisa los mensajes en rojo bajo cada campo.", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * Escala común 0 a 4 (contraparte 3.2). Muestra el número y la etiqueta; el color es solo apoyo.
 * @param valor valor elegido o Escala.SIN_SELECCION si todavía no se elige.
 */
@Composable
fun EscalaField(label: String, valor: Int, error: String?, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (n in Escala.MINIMO..Escala.MAXIMO) {
                FilterChip(
                    selected = valor == n,
                    onClick = { onChange(n) },
                    label = { Text("$n", style = MaterialTheme.typography.titleMedium) },
                    modifier = Modifier.weight(1f).semantics { contentDescription = "$label: ${Escala.texto(n)}" }
                )
            }
        }
        Text(
            if (Escala.esValido(valor)) Escala.texto(valor) else "0 sin síntomas · 1 leve · 2 moderada · 3 marcada · 4 severa",
            style = MaterialTheme.typography.bodySmall,
            color = if (Escala.esValido(valor)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        MensajeError(error)
    }
}

/**
 * Lista cerrada del catálogo + opción obligatoria «Otro (especificar)» (contraparte 4.1).
 * Si se elige «Otro», aparece (animado) un campo para escribir cuál.
 */
@Composable
fun SelectConOtro(
    label: String, valor: String, opciones: List<String>, textoOtro: String, error: String?,
    onChange: (String) -> Unit, onTextoOtro: (String) -> Unit
) {
    Column {
        SelectField(label, valor, opciones + Catalogo.OTRO, onChange)
        AnimatedVisibility(visible = valor == Catalogo.OTRO, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            OutlinedTextField(
                value = textoOtro, onValueChange = onTextoOtro, singleLine = true,
                label = { Text("Especifica «Otro»") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
        MensajeError(error)
    }
}
