package com.losk.lemacdatalab.data.remote

import com.losk.lemacdatalab.model.Ambito
import com.losk.lemacdatalab.model.Recurso
import com.losk.lemacdatalab.model.TipoRecurso
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

/**
 * Integración GET con Retrofit (semana 13).
 * Flujo: Compose → CatalogoViewModel → LemacRepository → CatalogoApiService → Retrofit → API (GET /catalogo).
 *
 * JSON que recibe la app (ver docs/API.md):
 * [ { "id": "dbt-atencion", "ambito": "DBT", "tipo": "HABILIDAD",
 *     "titulo": "Atención plena", "contenido": "Entrada ilustrativa..." }, ... ]
 */

/** data class que representa cada objeto del JSON. Gson llena los campos por nombre. */
data class RecursoDto(
    val id: String?,
    val ambito: String?,
    val tipo: String?,
    val titulo: String?,
    val contenido: String?
)

/**
 * Convierte el DTO de la API en el modelo de la app.
 * Devuelve null si el servidor envía un dato incompleto o un ámbito/tipo desconocido (no rompe la pantalla).
 */
fun RecursoDto.aDominio(): Recurso? {
    val ambitoValido = Ambito.entries.firstOrNull { it.name == ambito } ?: return null
    val tipoValido = TipoRecurso.entries.firstOrNull { it.name == tipo } ?: return null
    if (id.isNullOrBlank() || titulo.isNullOrBlank() || contenido.isNullOrBlank()) return null
    return Recurso(id = id, ambito = ambitoValido, tipo = tipoValido, titulo = titulo, contenido = contenido, pendiente = false)
}

/** Contrato de la API. Retrofit genera la implementación. */
interface CatalogoApiService {
    @GET("catalogo")
    suspend fun obtenerCatalogo(): List<RecursoDto>
}

/** Crea el cliente Retrofit para la URL de la API de prueba configurada en Perfil. */
object RetrofitClient {
    fun crear(urlBase: String): CatalogoApiService {
        // Retrofit exige que la URL base termine en "/".
        val url = if (urlBase.endsWith("/")) urlBase else "$urlBase/"
        return Retrofit.Builder()
            .baseUrl(url)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CatalogoApiService::class.java)
    }
}
