package com.losk.lemacdatalab.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.losk.lemacdatalab.data.AppState
import com.losk.lemacdatalab.model.*
import com.losk.lemacdatalab.ui.*
import java.time.LocalDate

/** Listado por fecha con filtro por ámbito y rango de fechas (contraparte 5.1). */
@Composable
fun HistorialScreen(state: AppState, ambito: Ambito?, onScope: (Ambito?) -> Unit, busy: Boolean, error: String?, onEdit: (Registro) -> Unit, onDelete: (Registro) -> Unit) {
    var desde by rememberSaveable { mutableStateOf("") }
    var hasta by rememberSaveable { mutableStateOf("") }
    var borrar by remember { mutableStateOf<Registro?>(null) }
    var verVersiones by remember { mutableStateOf<Registro?>(null) }
    fun parse(s: String) = if (s.isBlank()) null else runCatching { LocalDate.parse(s) }.getOrNull()
    val inicio = parse(desde); val fin = parse(hasta)
    val dateError = when {
        (desde.isNotBlank() && inicio == null) || (hasta.isNotBlank() && fin == null) -> "Usa fechas válidas con formato AAAA-MM-DD."
        inicio != null && fin != null && inicio > fin -> "La fecha inicial debe ser anterior a la final."
        else -> null
    }
    val registros = if (dateError == null) filtrarRegistros(state.registros, ambito, inicio, fin) else emptyList()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Mi historial", style = MaterialTheme.typography.headlineMedium); ScopeSelector(ambito, onScope) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(desde, { desde = it }, label = { Text("Desde") }, placeholder = { Text("AAAA-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(hasta, { hasta = it }, label = { Text("Hasta") }, placeholder = { Text("AAAA-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            TextButton(onClick = { desde = ""; hasta = ""; onScope(null) }) { Text("Limpiar filtros") }
            dateError?.let { ErrorPanel(it) }
            error?.let { ErrorPanel(it) }
        }
        item { Text("${registros.size} registros", style = MaterialTheme.typography.titleSmall) }
        if (registros.isEmpty() && dateError == null) item {
            Text("No hay registros en este periodo. Puedes crear uno desde Inicio o cambiar los filtros.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(registros, key = { it.id }) { r ->
            val versiones = state.versiones[r.id].orEmpty()
            Card(Modifier.fillMaxWidth().animateContentSize()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(r.ambito.titulo, style = MaterialTheme.typography.labelLarge, color = colorAmbito(r.ambito))
                        if (r.editado) Text("· editado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                    }
                    Text(r.categoria, style = MaterialTheme.typography.titleMedium)
                    Text("${fechaTexto(r.fecha)} · ${if (r.pendiente) "Pendiente de sincronizar" else "Sincronizado"}", style = MaterialTheme.typography.bodySmall)
                    DetalleRegistro(r, state)
                    Row {
                        TextButton(onClick = { onEdit(r) }, enabled = !busy) { Text("Corregir") }
                        TextButton(onClick = { borrar = r }, enabled = !busy) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                        if (versiones.isNotEmpty()) TextButton(onClick = { verVersiones = r }) { Text("Versiones (${versiones.size})") }
                    }
                }
            }
        }
    }
    borrar?.let { r -> AlertDialog(onDismissRequest = { borrar = null }, title = { Text("Eliminar registro") },
        text = { Text("El registro dejará de verse y de contar en «Mi evolución». Se conserva internamente para la trazabilidad y se informará como eliminado al sincronizar.") },
        confirmButton = { TextButton(onClick = { onDelete(r); borrar = null }, enabled = !busy, modifier = Modifier.testTag("confirmarEliminar")) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { borrar = null }) { Text("Cancelar") } }) }
    verVersiones?.let { r -> AlertDialog(onDismissRequest = { verVersiones = null }, title = { Text("Versiones anteriores") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.versiones[r.id].orEmpty().forEach { v ->
                    Column {
                        Text("Versión del ${fechaTexto(v.fechaVersion)}", style = MaterialTheme.typography.labelLarge)
                        Text(v.registro.categoria, style = MaterialTheme.typography.bodyMedium)
                        DetalleRegistro(v.registro, state)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { verVersiones = null }) { Text("Cerrar") } }) }
}

/** Valores del registro con número y etiqueta de la escala 0 a 4. */
@Composable
fun DetalleRegistro(r: Registro, state: AppState) {
    when (r.ambito) {
        Ambito.ANIMO -> {
            Text("Depresión: ${Escala.texto(r.intensidad)} · Elevación: ${Escala.texto(r.elevacion)}", style = MaterialTheme.typography.bodySmall)
            r.horasSueno?.let { Text("Horas de sueño: $it", style = MaterialTheme.typography.bodySmall) }
        }
        Ambito.ADICCIONES -> Text("Impulso: ${Escala.texto(r.intensidad)}", style = MaterialTheme.typography.bodySmall)
        Ambito.DBT -> Text("Intensidad emocional: ${Escala.texto(r.intensidad)}", style = MaterialTheme.typography.bodySmall)
        Ambito.NEURODESARROLLO -> Text("Sobrecarga: ${Escala.texto(r.intensidad)}", style = MaterialTheme.typography.bodySmall)
    }
    Text(r.contexto)
    if (r.estrategia.isNotBlank() && r.ambito != Ambito.DBT) Text("Estrategia / acción: ${r.estrategia}")
    when (r.ambito) {
        Ambito.DBT, Ambito.NEURODESARROLLO -> Text("Utilidad / resultado percibido: ${r.resultado}/5")
        Ambito.ADICCIONES -> {
            Text("Objetivo: ${EstadoObjetivo.desde(r.resultado)?.titulo.orEmpty()}")
            state.objetivos.find { it.id == r.objetivoId }?.let { Text(it.descripcion, style = MaterialTheme.typography.bodySmall) }
        }
        else -> Unit
    }
    if (r.nota.isNotBlank()) Text(r.nota)
}
