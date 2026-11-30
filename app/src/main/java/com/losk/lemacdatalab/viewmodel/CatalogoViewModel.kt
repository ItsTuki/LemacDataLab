package com.losk.lemacdatalab.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.losk.lemacdatalab.data.LemacRepository
import com.losk.lemacdatalab.model.Recurso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Los tres estados de una petición de red: Cargando → Datos  o  Cargando → Error. */
sealed interface CatalogoUiState {
    data object Cargando : CatalogoUiState
    data class Datos(val recursos: List<Recurso>) : CatalogoUiState
    data class Error(val mensaje: String) : CatalogoUiState
}

/**
 * ViewModel de la consulta GET /catalogo (Retrofit).
 * Compose → CatalogoViewModel → LemacRepository → CatalogoApiService → Retrofit → API.
 */
class CatalogoViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LemacRepository.get(application)

    private val mutableState = MutableStateFlow<CatalogoUiState>(CatalogoUiState.Cargando)
    val state: StateFlow<CatalogoUiState> = mutableState.asStateFlow()

    fun cargar() {
        mutableState.value = CatalogoUiState.Cargando
        viewModelScope.launch {
            try {
                val recursos = repository.catalogoRemoto()
                mutableState.value = CatalogoUiState.Datos(recursos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.value = CatalogoUiState.Error(
                    "No se pudo conectar con la API de prueba (${repository.state.value.apiUrl}). " +
                        "Revisa que esté encendida y vuelve a intentar."
                )
            }
        }
    }
}
