package com.losk.lemacdatalab.viewmodel

import androidx.lifecycle.ViewModel
import com.losk.lemacdatalab.model.Ambito
import com.losk.lemacdatalab.model.Catalogo
import com.losk.lemacdatalab.model.Escala
import com.losk.lemacdatalab.model.Registro
import com.losk.lemacdatalab.model.Validaciones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/** Todo lo que la pantalla del formulario necesita dibujar. La pantalla NO guarda estado propio. */
data class RegistroFormState(
    val id: String = UUID.randomUUID().toString(),
    val fecha: Long = System.currentTimeMillis(),
    val intensidad: Int = Escala.SIN_SELECCION,
    val elevacion: Int = Escala.SIN_SELECCION,
    /** Texto del campo «Horas de sueño» (opcional). Se convierte a número al guardar. */
    val horasSueno: String = "",
    val altoRiesgo: Boolean = false,
    /** Opción elegida en la lista (puede ser «Otro (especificar)»). */
    val categoria: String = "",
    val categoriaOtro: String = "",
    val estrategia: String = "",
    val estrategiaOtro: String = "",
    val contexto: String = "",
    val resultado: Int = 0,
    val nota: String = "",
    val objetivoId: String? = null,
    val editado: Boolean = false,
    /** Mensaje de error por campo (clave = nombre del campo). Vacío = sin errores. */
    val errores: Map<String, String> = emptyMap(),
    /** Se activa al primer intento de guardar; desde ahí los errores se actualizan en tiempo real. */
    val intentoGuardar: Boolean = false
)

/**
 * ViewModel del formulario de registro (los 4 ámbitos).
 * Interfaz → evento (onXxx) → ViewModel valida → nuevo estado → Interfaz se redibuja.
 */
class RegistroFormViewModel(
    private val ambito: Ambito,
    private val owner: String,
    existente: Registro?,
    objetivoPorDefecto: String? = null
) : ViewModel() {

    private val mutableState = MutableStateFlow(estadoInicial(existente, objetivoPorDefecto))
    val state: StateFlow<RegistroFormState> = mutableState.asStateFlow()

    private fun estadoInicial(existente: Registro?, objetivoPorDefecto: String?): RegistroFormState {
        if (existente == null) {
            return RegistroFormState(
                categoria = if (ambito == Ambito.ADICCIONES) "Impulso" else "",
                objetivoId = if (ambito == Ambito.ADICCIONES) objetivoPorDefecto else null
            )
        }
        val (categoria, categoriaOtro) = Catalogo.separar(existente.categoria)
        val (estrategia, estrategiaOtro) = Catalogo.separar(existente.estrategia)
        return RegistroFormState(
            id = existente.id, fecha = existente.fecha, intensidad = existente.intensidad,
            elevacion = existente.elevacion, horasSueno = existente.horasSueno?.toString() ?: "",
            altoRiesgo = existente.altoRiesgo,
            categoria = categoria, categoriaOtro = categoriaOtro,
            estrategia = estrategia, estrategiaOtro = estrategiaOtro,
            contexto = existente.contexto, resultado = existente.resultado, nota = existente.nota,
            objetivoId = existente.objetivoId ?: objetivoPorDefecto, editado = existente.editado
        )
    }

    // ---- Eventos que envía la pantalla ----
    fun onIntensidad(v: Int) = cambiar { it.copy(intensidad = v) }
    fun onElevacion(v: Int) = cambiar { it.copy(elevacion = v) }
    fun onHorasSueno(v: String) = cambiar { it.copy(horasSueno = v.filter(Char::isDigit).take(2)) }
    fun onAltoRiesgo(v: Boolean) = cambiar { it.copy(altoRiesgo = v) }
    fun onCategoria(v: String) = cambiar { it.copy(categoria = v) }
    fun onCategoriaOtro(v: String) = cambiar { it.copy(categoriaOtro = v) }
    /** En DBT la categoría es la habilidad practicada y se guarda también como estrategia. */
    fun onHabilidad(v: String) = cambiar { it.copy(categoria = v, estrategia = v) }
    fun onContexto(v: String) = cambiar { it.copy(contexto = v) }
    fun onEstrategia(v: String) = cambiar { it.copy(estrategia = v) }
    fun onEstrategiaOtro(v: String) = cambiar { it.copy(estrategiaOtro = v) }
    fun onResultado(v: Int) = cambiar { it.copy(resultado = v) }
    fun onNota(v: String) = cambiar { it.copy(nota = v) }

    /**
     * Valida el formulario. Si hay errores los publica en el estado y devuelve null;
     * si es válido devuelve el Registro listo para guardar.
     */
    fun intentarGuardar(): Registro? {
        val registro = construir(mutableState.value)
        val errores = Validaciones.registroCampos(registro)
        mutableState.update { it.copy(errores = errores, intentoGuardar = true) }
        return if (errores.isEmpty()) registro else null
    }

    private fun cambiar(transformar: (RegistroFormState) -> RegistroFormState) {
        mutableState.update { actual ->
            val nuevo = transformar(actual)
            // Después del primer intento, corregir un campo limpia su error al instante.
            if (nuevo.intentoGuardar) nuevo.copy(errores = Validaciones.registroCampos(construir(nuevo))) else nuevo
        }
    }

    private fun construir(s: RegistroFormState): Registro {
        val categoria = Catalogo.valorFinal(s.categoria, s.categoriaOtro)
        // En DBT la habilidad (categoría) es también la estrategia.
        val estrategia = if (ambito == Ambito.DBT) categoria else Catalogo.valorFinal(s.estrategia, s.estrategiaOtro)
        val esAnimo = ambito == Ambito.ANIMO
        return Registro(
            id = s.id, usuarioId = owner, ambito = ambito, fecha = s.fecha,
            intensidad = s.intensidad,
            elevacion = if (esAnimo) s.elevacion else Escala.SIN_SELECCION,
            horasSueno = if (esAnimo) s.horasSueno.toIntOrNull() else null,
            altoRiesgo = esAnimo && s.altoRiesgo,
            categoria = categoria.trim(), contexto = s.contexto.trim(), estrategia = if (esAnimo) "" else estrategia.trim(),
            resultado = s.resultado, nota = s.nota.trim(),
            objetivoId = if (ambito == Ambito.ADICCIONES) s.objetivoId else null,
            editado = s.editado
        )
    }
}
