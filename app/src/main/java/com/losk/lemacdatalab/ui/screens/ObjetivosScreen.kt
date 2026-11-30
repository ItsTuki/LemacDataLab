package com.losk.lemacdatalab.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.losk.lemacdatalab.data.AppState
import com.losk.lemacdatalab.model.Ambito
import com.losk.lemacdatalab.model.EstadoObjetivo
import com.losk.lemacdatalab.model.Objetivo
import com.losk.lemacdatalab.ui.ErrorPanel
import com.losk.lemacdatalab.viewmodel.AppViewModel

/**
 * Objetivo personal de prueba (contraparte 4.2). Viene PREDEFINIDO en el perfil (dataset/API):
 * aquí solo se consulta su avance y, opcionalmente, se ajusta su descripción.
 */
@Composable
fun ObjetivosScreen(state: AppState, busy: Boolean, error: String?, vm: AppViewModel) {
    var editando by remember { mutableStateOf<Objetivo?>(null) }
    val objetivos = state.objetivos.filterNot { it.eliminado }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Mi objetivo de prueba", style = MaterialTheme.typography.headlineSmall)
            Text("Está definido en tu perfil, como lo haría tu profesional tratante (dato ficticio). En cada registro de Adicciones marcas si lo cumpliste.",
                style = MaterialTheme.typography.bodyMedium)
            error?.let { ErrorPanel(it) }
        }
        if (objetivos.isEmpty()) item { Text("Tu perfil no tiene un objetivo asignado.") }
        items(objetivos, key = { it.id }) { o ->
            val propios = state.registrosVisibles.filter { it.ambito == Ambito.ADICCIONES && it.objetivoId == o.id }
            val cumplidos = o.progreso(state.registros)
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(o.descripcion, style = MaterialTheme.typography.titleMedium)
                    // Animación con propósito: al registrar un «Cumplido» la barra avanza suavemente y el usuario ve que su registro sumó.
                    val avance by animateFloatAsState((cumplidos.toFloat() / o.meta).coerceIn(0f, 1f), tween(600), label = "avanceObjetivo")
                    LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth())
                    Text("$cumplidos de ${o.meta} días cumplidos")
                    EstadoObjetivo.entries.forEach { estado ->
                        Text("${estado.titulo}: ${propios.count { it.resultado == estado.valor }}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { editando = o; vm.limpiarError() }, enabled = !busy) { Text("Ajustar descripción") }
                }
            }
        }
    }
    editando?.let { o ->
        var descripcion by rememberSaveable(o.id) { mutableStateOf(o.descripcion) }
        AlertDialog(onDismissRequest = { editando = null }, title = { Text("Ajustar descripción") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(descripcion, { descripcion = it }, label = { Text("Descripción (ficticia)") }, modifier = Modifier.fillMaxWidth())
                    error?.let { ErrorPanel(it) }
                }
            },
            confirmButton = { TextButton(onClick = { vm.guardar(o.copy(descripcion = descripcion.trim())) { editando = null } }, enabled = !busy) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { editando = null }) { Text("Cancelar") } })
    }
}
