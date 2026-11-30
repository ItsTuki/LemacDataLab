# Lemac DataLab — MVP Android (versión Final)

Aplicación móvil académica de autorregistro en **Neurodesarrollo, Habilidades DBT, Estado de ánimo y Adicciones**, desarrollada para el socio formador Lemac DataLab (DSY1105 Desarrollo de Aplicaciones Móviles, Duoc UC).

> MVP académico con datos **ficticios**. No entrega diagnósticos, no indica tratamientos y no es un servicio de urgencias.

## Problemática

Las actividades y registros de los cuatro ámbitos están dispersos entre notas, recordatorios y documentos. La persona pierde continuidad, genera registros inconsistentes y le cuesta revisar su historial.

## Solución

Un punto único en el celular para registrar en pocos pasos, revisar «Mi evolución», corregir o eliminar registros con trazabilidad, recibir recordatorios discretos y recibir un aviso de apoyo ante valores críticos. Funciona sin conexión y sincroniza con una API de prueba.

## Integrantes

Aníbal Romero · Luis Ahumada · Sebastián Cortés · Cristian Villavicencio

## Tecnologías

Kotlin · Jetpack Compose (Material 3) · Navigation Compose · ViewModel + StateFlow (MVVM) · **Room (SQLite)** con KSP · **Retrofit + Gson** · WorkManager · AlarmManager y notificaciones · Android Keystore · JUnit · API de prueba en Python.

## Arquitectura

```
Compose (ui/screens) → ViewModel (viewmodel/) → LemacRepository (data/) ─┬→ LemacDatabase → DAO → Room → SQLite
                                                                         ├→ RetrofitClient → CatalogoApiService → GET /catalogo
                                                                         └→ ApiClient → POST /sync (WorkManager)
```

| Paquete | Qué contiene |
| --- | --- |
| `model/` | Datos del dominio (`Domain.kt`), validaciones (`Validaciones.kt`), reglas de la contraparte (`Reglas.kt`), catálogo base y consentimiento |
| `data/` | `LemacRepository`, `LemacDatabase`, `ApiClient`, `JsonCodec` |
| `data/room/` | Entity (`Entidades.kt`), DAO (`Daos.kt`) y `AppDatabase` |
| `data/remote/` | Retrofit: `RecursoDto`, `CatalogoApiService`, `RetrofitClient` |
| `data/security/` | Cifrado con Android Keystore |
| `viewmodel/` | `AppViewModel`, `RegistroFormViewModel`, `CatalogoViewModel` |
| `ui/` | Pantallas, `navigation/Rutas.kt`, componentes reutilizables (escala, gráficos, aviso crítico) |
| `session/` | Cierre de sesión por inactividad |
| `notifications/`, `sync/` | Recordatorios locales y sincronización en segundo plano |

## Abrir y ejecutar

1. Abre esta carpeta en Android Studio y espera **Gradle Sync** (SDK 37, AGP 9.3.3, Gradle 9.5.0, Android mínimo API 33).
2. Ejecuta ▶ Run en un emulador o teléfono.
3. Ingresa con `demo` / `Demo12345!` y acepta el consentimiento.

Desde PowerShell:

```powershell
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

## Cuentas sintéticas

| Alias | Contraseña | Rol |
| --- | --- | --- |
| demo | Demo12345! | Usuario |
| contenidos_demo | Demo12345! | Responsable de contenidos |

## API de prueba (mock propio, como pidió la contraparte)

```powershell
python .\backend\api.py
```

- Emulador: `http://10.0.2.2:8080` · Teléfono por USB: `adb reverse tcp:8080 tcp:8080` y `http://127.0.0.1:8080`.
- En la app: **Perfil → API de prueba → Vincular API**. La pestaña **Recursos → Desde la API** hace el GET con Retrofit.
- Endpoints y ejemplos JSON: [docs/API.md](docs/API.md).

## Documentación

- [docs/DEFENSA.md](docs/DEFENSA.md): dónde está cada cosa según la rúbrica del Parcial 3 y cambios para practicar en vivo.
- [docs/CAMBIOS_FINAL.md](docs/CAMBIOS_FINAL.md): qué se tomó de cada rama y qué se corrigió según la contraparte.
- [docs/PRUEBAS.md](docs/PRUEBAS.md): pruebas JUnit (entrada, resultado esperado, assert) y la prueba que falló y se corrigió.
- [docs/API.md](docs/API.md): endpoints, JSON y data class.
- [docs/RELEASE.md](docs/RELEASE.md): generar e instalar el APK firmado (semana 15).
- [docs/VIDEO_HITO2.md](docs/VIDEO_HITO2.md): guion de 90 segundos para el video.

## Pruebas

```powershell
.\gradlew.bat :app:testDebugUnitTest          # 21 pruebas JUnit de reglas y validaciones
cd backend; python -m unittest -v test_api    # 15 pruebas de la API
.\gradlew.bat :app:connectedDebugAndroidTest  # pruebas en emulador (Room, interfaz, sync, notificaciones)
```

El código no contiene credenciales reales; las claves de firma se leen de `keystore.properties`, que está ignorado por Git.
