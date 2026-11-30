@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.losk.lemacdatalab.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.losk.lemacdatalab.data.AppState
import com.losk.lemacdatalab.model.*
import com.losk.lemacdatalab.ui.colorAmbito
import com.losk.lemacdatalab.ui.components.GraficoLineas
import com.losk.lemacdatalab.ui.components.Leyenda
import java.time.LocalDate

/**
 * Pantalla inicial «Mi evolución» (contraparte 3.1 y 5.1):
 * - acción principal «Registro de hoy» (flujo unificado por los 4 ámbitos);
 * - un gráfico por ámbito para 7 o 30 días (en Ánimo, depresión y elevación como dos líneas);
 * - acceso a cada módulo independiente.
 */
@Composable
fun InicioScreen(
    state: AppState,
    onRegistroHoy: () -> Unit,
    onModule: (Ambito) -> Unit,
    onHistory: (Ambito?) -> Unit,
    onGoals: () -> Unit
) {
    var dias by rememberSaveable { mutableIntStateOf(7) }
    val hoy = LocalDate.now()
    val visibles = state.registrosVisibles
    val hechosHoy = Ambito.entries.filter { Reglas.registroDelDia(visibles, it, System.currentTimeMillis()) != null }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Hola, ${state.cuenta!!.alias}", style = MaterialTheme.typography.headlineMedium)
            Text("Mi evolución", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Registro de hoy", style = MaterialTheme.typography.titleLarge)
                    Text("Recorre los cuatro ámbitos en una sola sesión. Puedes omitir cualquiera.", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Ambito.entries.forEach { a ->
                            AssistChip(onClick = { onModule(a) }, label = { Text((if (a in hechosHoy) "✓ " else "") + a.titulo) })
                        }
                    }
                    Button(onClick = onRegistroHoy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("registroHoy")) {
                        Text(if (hechosHoy.size == Ambito.entries.size) "Revisar registro de hoy" else "Comenzar registro de hoy")
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(dias == 7, { dias = 7 }, label = { Text("7 días") })
                FilterChip(dias == 30, { dias = 30 }, label = { Text("30 días") })
            }
            Text("Un día sin registro aparece vacío: no significa «sin síntomas».", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Ambito.entries.forEach { a ->
            item(key = a.name) { TarjetaAmbito(a, visibles, dias, hoy, onModule, onHistory) }
        }
        item { OutlinedButton({ onHistory(null) }, Modifier.fillMaxWidth()) { Text("Ver historial completo") } }
        item { OutlinedButton(onGoals, Modifier.fillMaxWidth()) { Text("Mi objetivo de prueba") } }
        item {
            Text("${state.pendientes} cambios pendientes de sincronizar · ${state.mensajeSync}", style = MaterialTheme.typography.bodySmall)
            Text("MVP académico · Usa únicamente datos ficticios. No es diagnóstico, tratamiento ni servicio de urgencias.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TarjetaAmbito(a: Ambito, registros: List<Registro>, dias: Int, hoy: LocalDate, onModule: (Ambito) -> Unit, onHistory: (Ambito?) -> Unit) {
    val color = colorAmbito(a)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = color.copy(alpha = .08f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(a.titulo, style = MaterialTheme.typography.titleMedium, color = color)
            if (a == Ambito.ANIMO) {
                val (depresion, elevacion) = Evolucion.serieAnimo(registros, dias, hoy)
                val colorDepresion = Color(0xFF3B6FB6)
                val colorElevacion = Color(0xFFC0632B)
                Text("${Evolucion.diasConRegistro(depresion)} de $dias días con registro", style = MaterialTheme.typography.bodySmall)
                GraficoLineas(
                    series = listOf(depresion to colorDepresion, elevacion to colorElevacion), minimo = -4, maximo = 4,
                    descripcion = "Ánimo de los últimos $dias días: depresión hacia abajo y elevación hacia arriba"
                )
                Row {
                    Leyenda("Depresión (−4 a 0)", colorDepresion)
                    Leyenda("Elevación (0 a +4)", colorElevacion)
                }
            } else {
                val serie = Evolucion.serieDiaria(registros, a, dias, hoy)
                Text("${Evolucion.diasConRegistro(serie)} de $dias días con registro · intensidad 0 a 4", style = MaterialTheme.typography.bodySmall)
                GraficoLineas(listOf(serie to color), minimo = 0, maximo = 4, descripcion = "Intensidad de ${a.titulo} de los últimos $dias días")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onModule(a) }) { Text("Registrar") }
                TextButton(onClick = { onHistory(a) }) { Text("Historial") }
            }
        }
    }
}
