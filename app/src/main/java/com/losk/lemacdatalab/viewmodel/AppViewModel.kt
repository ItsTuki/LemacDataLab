package com.losk.lemacdatalab.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.losk.lemacdatalab.data.LemacRepository
import com.losk.lemacdatalab.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel principal: recibe los eventos de las pantallas y llama al Repository dentro de viewModelScope.
 * Expone el estado con StateFlow; Compose lo observa con collectAsStateWithLifecycle y se redibuja.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LemacRepository.get(application)
    val state = repository.state

    private val mutableError = MutableStateFlow<String?>(null)
    val error = mutableError.asStateFlow()

    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()

    /** Registro con valor crítico recién guardado: la interfaz muestra el aviso de apoyo (contraparte 3.3). */
    private val mutableAlertaCritica = MutableStateFlow<Registro?>(null)
    val alertaCritica = mutableAlertaCritica.asStateFlow()

    fun limpiarError() { mutableError.value = null }
    fun cerrarAlertaCritica() { mutableAlertaCritica.value = null }

    private fun ejecutar(block: suspend () -> Unit, completed: () -> Unit = {}) {
        if (mutableBusy.value) return
        mutableBusy.value = true; mutableError.value = null
        viewModelScope.launch {
            try { block(); completed() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableError.value = e.message ?: "No se pudo completar la operación. Inténtalo de nuevo." }
            finally { mutableBusy.value = false }
        }
    }

    fun ingresar(alias: String, password: String, registrar: Boolean) = ejecutar({ repository.ingresar(alias, password, registrar) })
    fun salir() = ejecutar({ repository.salir() })

    /** Cierre automático por inactividad: no usa ejecutar() para no depender de que otra operación termine. */
    fun salirPorInactividad() {
        viewModelScope.launch { repository.salir(porInactividad = true) }
    }

    fun registrarActividad(ahora: Long) = repository.registrarActividad(ahora)
    fun aceptarConsentimiento() = ejecutar({ repository.aceptarConsentimiento() })

    /** Guarda el registro. Si tiene un valor crítico, se guarda igual y después se muestra el aviso. */
    fun guardar(r: Registro, done: () -> Unit) = ejecutar({ repository.guardar(r) }) {
        if (Reglas.esCritico(r)) mutableAlertaCritica.value = r
        done()
    }

    fun eliminar(r: Registro, done: () -> Unit = {}) = ejecutar({ repository.guardar(r.copy(eliminado = true)) }, done)
    fun guardar(o: Objetivo, done: () -> Unit = {}) = ejecutar({ repository.guardar(o) }, done)
    fun guardar(r: Recurso, done: () -> Unit) = ejecutar({ repository.guardar(r) }, done)
    fun recordatorio(r: Recordatorio) = ejecutar({ repository.recordatorio(r) })
    fun conectar(url: String, password: String) = ejecutar({ repository.conectar(url, password) })
    fun sincronizar() = ejecutar({ repository.sincronizar() })
}
