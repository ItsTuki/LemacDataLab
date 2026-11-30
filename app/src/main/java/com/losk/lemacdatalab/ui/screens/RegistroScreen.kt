@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.losk.lemacdatalab.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.losk.lemacdatalab.data.AppState
import com.losk.lemacdatalab.model.*
import com.losk.lemacdatalab.ui.*
import com.losk.lemacdatalab.ui.components.EscalaField
import com.losk.lemacdatalab.ui.components.MensajeError
import com.losk.lemacdatalab.ui.components.ResumenErrores
import com.losk.lemacdatalab.ui.components.SelectConOtro
import com.losk.lemacdatalab.viewmodel.RegistroFormViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

fun fechaTexto(value: Long): String = Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))

/** Escala de 1 a 5 para datos que NO son intensidad (utilidad o resultado percibido). */
@Composable
fun ScaleField(label: String, value: Int, error: String? = null, onChange: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { n -> FilterChip(value == n, { onChange(n) }, label = { Text("$n") }, modifier = Modifier.weight(1f)) }
        }
        Text("1 = poco · 5 = mucho", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MensajeError(error)
    }
}

/** Lista desplegable con mensaje de error debajo (SelectField no muestra errores por sí mismo). */
@Composable
private fun CampoSelect(label: String, value: String, options: List<String>, error: String?, onChange: (String) -> Unit) {
    Column {
        SelectField(label, value, options, onChange)
        MensajeError(error)
    }
}

/**
 * Pantalla del formulario de registro. No guarda estado propio: lo administra RegistroFormViewModel
 * (valores, validaciones y errores por campo). La pantalla solo dibuja y envía eventos.
 *
 * @param pasoHoy si no es null, el formulario es un paso del flujo «Registro de hoy» (1 a 4) y se puede omitir.
 */
@Composable
fun RegistroScreen(
    a: Ambito, owner: String, existente: Registro?, state: AppState, busy: Boolean, error: String?,
    pasoHoy: Int? = null, onOmitir: () -> Unit = {}, onSave: (Registro) -> Unit
) {
    val objetivo = state.objetivos.firstOrNull { !it.eliminado }
    // Una "sesión" por apertura del formulario (sobrevive a girar la pantalla, pero no reutiliza datos de un formulario anterior).
    val sesion = rememberSaveable(a, existente?.id) { UUID.randomUUID().toString() }
    val factory = remember(sesion) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = RegistroFormViewModel(a, owner, existente, objetivo?.id) as T
        }
    }
    val form: RegistroFormViewModel = viewModel(key = "registro-$sesion", factory = factory)
    val f by form.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val catalogo = state.recursos.filter { !it.eliminado && it.ambito == a }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (pasoHoy != null) {
                LinearProgressIndicator(progress = { pasoHoy / Ambito.entries.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                Text("Registro de hoy · paso $pasoHoy de ${Ambito.entries.size}", style = MaterialTheme.typography.labelLarge)
            }
            ResumenErrores(f.errores.size)
            Surface(color = colorAmbito(a).copy(alpha = .10f), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(if (existente == null) "Nuevo registro" else "Corregir registro", style = MaterialTheme.typography.headlineSmall)
                    Text(a.descripcion)
                    Text(fechaTexto(f.fecha), style = MaterialTheme.typography.bodySmall)
                    if (existente != null) {
                        Text(
                            "Hay un solo registro por día y ámbito. Al guardar se conserva la versión anterior.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            when (a) {
                Ambito.NEURODESARROLLO -> CamposNeurodesarrollo(f, form, catalogo)
                Ambito.DBT -> CamposDbt(f, form, catalogo)
                Ambito.ANIMO -> CamposAnimo(f, form, catalogo)
                Ambito.ADICCIONES -> CamposAdicciones(f, form, catalogo, objetivo)
            }

            val recursoElegido = catalogo.find { it.titulo == if (a == Ambito.DBT) f.categoria else f.estrategia }
            recursoElegido?.let { Text(it.contenido, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

            OutlinedTextField(f.nota, form::onNota, label = { Text("Nota opcional") },
                isError = f.errores["nota"] != null,
                supportingText = { Text(f.errores["nota"] ?: "${f.nota.length}/1000 · Usa datos ficticios") },
                modifier = Modifier.fillMaxWidth().testTag("nota"), minLines = 3)
            error?.let { ErrorPanel(it) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (pasoHoy != null) {
                OutlinedButton(onClick = onOmitir, enabled = !busy, modifier = Modifier.heightIn(min = 52.dp).testTag("omitirPaso")) { Text("Omitir") }
            }
            Button(onClick = {
                val registro = form.intentarGuardar()
                if (registro != null) onSave(registro) else scope.launch { scroll.animateScrollTo(0) }
            }, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("guardarRegistro")) {
                Text(when {
                    busy -> "Guardando…"
                    pasoHoy != null && pasoHoy < Ambito.entries.size -> "Guardar y seguir"
                    else -> "Guardar registro"
                })
            }
        }
    }
}

@Composable
private fun CampoContexto(label: String, f: com.losk.lemacdatalab.viewmodel.RegistroFormState, form: RegistroFormViewModel) {
    OutlinedTextField(f.contexto, form::onContexto, label = { Text(label) },
        isError = f.errores["contexto"] != null, supportingText = f.errores["contexto"]?.let { msg -> { Text(msg) } },
        modifier = Modifier.fillMaxWidth().testTag("contexto"), minLines = 2)
}

@Composable
private fun CamposNeurodesarrollo(f: com.losk.lemacdatalab.viewmodel.RegistroFormState, form: RegistroFormViewModel, catalogo: List<Recurso>) {
    OutlinedTextField(f.categoria, form::onCategoria, label = { Text("Rutina o tarea") },
        isError = f.errores["categoria"] != null, supportingText = f.errores["categoria"]?.let { msg -> { Text(msg) } },
        modifier = Modifier.fillMaxWidth().testTag("categoria"), singleLine = true)
    EscalaField("Intensidad de la sobrecarga", f.intensidad, f.errores["intensidad"], form::onIntensidad)
    CampoContexto("Contexto o situación de sobrecarga", f, form)
    SelectConOtro("Estrategia utilizada", f.estrategia, catalogo.filter { it.tipo == TipoRecurso.ESTRATEGIA }.map { it.titulo },
        f.estrategiaOtro, f.errores["estrategia"], form::onEstrategia, form::onEstrategiaOtro)
    ScaleField("Resultado percibido", f.resultado, f.errores["resultado"], form::onResultado)
}

@Composable
private fun CamposDbt(f: com.losk.lemacdatalab.viewmodel.RegistroFormState, form: RegistroFormViewModel, catalogo: List<Recurso>) {
    SelectConOtro("Habilidad practicada", f.categoria, catalogo.filter { it.tipo == TipoRecurso.HABILIDAD }.map { it.titulo },
        f.categoriaOtro, f.errores["categoria"], form::onHabilidad, form::onCategoriaOtro)
    EscalaField("Intensidad de la emoción", f.intensidad, f.errores["intensidad"], form::onIntensidad)
    CampoContexto("Emoción o situación asociada", f, form)
    ScaleField("Utilidad percibida", f.resultado, f.errores["resultado"], form::onResultado)
}

@Composable
private fun CamposAnimo(f: com.losk.lemacdatalab.viewmodel.RegistroFormState, form: RegistroFormViewModel, catalogo: List<Recurso>) {
    val categorias = catalogo.find { it.id == "animo-categorias" && it.tipo == TipoRecurso.PARAMETRO }?.contenido?.lines()?.map { it.trim() }
        ?: listOf("Muy bajo", "Bajo", "Neutral", "Bueno", "Muy bueno")
    SelectConOtro("Cómo describes tu ánimo", f.categoria, categorias, f.categoriaOtro, f.errores["categoria"], form::onCategoria, form::onCategoriaOtro)
    // Depresión y elevación se registran por separado (contraparte 3.2): no se combinan en un solo valor.
    EscalaField("Depresión", f.intensidad, f.errores["intensidad"], form::onIntensidad, Modifier.testTag("escalaDepresion"))
    EscalaField("Elevación", f.elevacion, f.errores["elevacion"], form::onElevacion, Modifier.testTag("escalaElevacion"))
    OutlinedTextField(f.horasSueno, form::onHorasSueno, label = { Text("Horas de sueño (opcional)") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = f.errores["horasSueno"] != null, supportingText = { Text(f.errores["horasSueno"] ?: "Número de 0 a 24") },
        modifier = Modifier.fillMaxWidth().testTag("horasSueno"))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = f.altoRiesgo, onCheckedChange = form::onAltoRiesgo)
        Text("Hoy sentí alto riesgo o síntomas como ver u oír cosas que otros no perciben", style = MaterialTheme.typography.bodyMedium)
    }
    CampoContexto("Contexto (casa, trabajo, estudio…)", f, form)
}

@Composable
private fun CamposAdicciones(f: com.losk.lemacdatalab.viewmodel.RegistroFormState, form: RegistroFormViewModel, catalogo: List<Recurso>, objetivo: Objetivo?) {
    CampoSelect("Tipo de registro", f.categoria, listOf("Impulso", "Evento de prueba"), f.errores["categoria"], form::onCategoria)
    EscalaField("Intensidad del impulso (craving)", f.intensidad, f.errores["intensidad"], form::onIntensidad)
    CampoContexto("Desencadenante del impulso", f, form)
    SelectConOtro("Acción protectora", f.estrategia, catalogo.filter { it.tipo == TipoRecurso.ACCION }.map { it.titulo },
        f.estrategiaOtro, f.errores["estrategia"], form::onEstrategia, form::onEstrategiaOtro)
    Column {
        Text("Estado de tu objetivo hoy", style = MaterialTheme.typography.titleSmall)
        Text(objetivo?.descripcion ?: "Sin objetivo asignado en el perfil", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EstadoObjetivo.entries.forEach { estado ->
                FilterChip(f.resultado == estado.valor, { form.onResultado(estado.valor) }, label = { Text(estado.titulo) })
            }
        }
        MensajeError(f.errores["resultado"])
    }
}
