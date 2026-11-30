# API de prueba (mock) — endpoints y JSON

La contraparte no entrega una API: cada equipo implementa la suya (respuesta 1.2). La nuestra está en `backend/api.py` (Python, sin dependencias) y guarda los datos en SQLite (`backend/lemac-demo.sqlite3`).

| Método | Ruta | Token | Para qué |
| --- | --- | --- | --- |
| GET | `/health` | No | Comprobar que el servicio está activo |
| POST | `/auth/login` | No | Inicio de sesión con usuario del dataset → token simulado (24 h) |
| POST | `/auth/register` | No | Registro de usuario ficticio (opcional) |
| GET | `/consentimiento` | No | Texto y versión vigente del consentimiento |
| POST | `/consentimiento` | Sí | Guardar versión y fecha aceptadas |
| GET | `/catalogo` | No | Catálogo de los 4 ámbitos (lo consume **Retrofit**) |
| GET | `/registros?desde=<ms>` | Sí | Cambios de registros desde una fecha (para sincronizar) |
| POST | `/sync` | Sí | Crear / actualizar / eliminar (borrado lógico) registros en lote |

## GET /catalogo — la integración con Retrofit

**Información que solicita:** el catálogo de habilidades DBT, estrategias, acciones protectoras y textos educativos que la pantalla **Recursos → Desde la API** muestra.

**JSON que recibe la app:**

```json
[
  {
    "id": "dbt-atencion",
    "ambito": "DBT",
    "tipo": "HABILIDAD",
    "titulo": "Atención plena",
    "contenido": "Entrada ilustrativa del catálogo académico...",
    "eliminado": false
  }
]
```

**data class** (`data/remote/CatalogoApi.kt`):

```kotlin
data class RecursoDto(val id: String?, val ambito: String?, val tipo: String?, val titulo: String?, val contenido: String?)
```

Gson llena cada campo por su nombre. `RecursoDto.aDominio()` lo convierte en `Recurso` y descarta datos incompletos o con un ámbito desconocido, así un dato malo de la API no rompe la pantalla.

**ApiService:**

```kotlin
interface CatalogoApiService {
    @GET("catalogo")
    suspend fun obtenerCatalogo(): List<RecursoDto>
}
```

**Flujo:** `RecursosScreen` → `CatalogoViewModel.cargar()` → `LemacRepository.catalogoRemoto()` → `RetrofitClient.crear(url)` → `GET /catalogo`.

**Estados en la interfaz** (`CatalogoUiState`): `Cargando` muestra un indicador, `Datos` muestra la lista y `Error` muestra un mensaje con el botón **Reintentar**. Para mostrar el estado Error, apaga la API y abre la pestaña.

## POST /auth/login

```json
// solicitud
{ "alias": "demo", "password": "Demo12345!" }
// respuesta
{ "token": "x8Yk...", "alias": "demo", "admin": false }
```

El token se guarda **cifrado** con el Android Keystore y se borra al cerrar sesión.

## POST /sync

```json
{
  "registros": [{
    "id": "7f0c...", "mutationId": "dispositivo:7f0c...:2", "ambito": "ANIMO",
    "fecha": 1795000000000, "modificado": 1795000500000,
    "intensidad": 2, "elevacion": 1, "horasSueno": 7, "altoRiesgo": false,
    "categoria": "Neutral", "contexto": "Casa", "estrategia": "", "resultado": 0,
    "nota": "", "objetivoId": null, "editado": true, "eliminado": false
  }],
  "objetivos": [],
  "recursos": []
}
```

La respuesta devuelve las listas completas de `registros`, `objetivos` y `recursos` de la cuenta.

**Reglas del servidor:**
- Escala común 0 a 4. En Ánimo `intensidad` es la depresión y `elevacion` va aparte.
- **Gana la última modificación, por registro** (campo `modificado`, contraparte 1.1). La versión que pierde se guarda en `item_versions`.
- Una eliminación es lógica (`eliminado: true`) y compite con las ediciones con la misma regla.
- El catálogo base (`catalogo.json`) no se edita: responde 403.
- El objetivo viene predefinido por cuenta (`objetivo-<alias>`); no se crean objetivos nuevos.
- `mutationId` hace que reenviar el mismo cambio no lo duplique.

## GET /registros?desde=1795000000000

```json
{ "desde": 1795000000000, "registros": [ { "id": "...", "modificado": 1795000500000, "...": "..." } ] }
```

## POST /consentimiento

```json
// solicitud (con Authorization: Bearer <token>)
{ "version": "1.0", "fecha": 1795000000000 }
// respuesta
{ "version": "1.0", "fecha": 1795000000000 }
```
