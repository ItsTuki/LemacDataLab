# Versión Final — de dónde salió cada parte y qué se corrigió

## Base combinada

| Origen | Qué se tomó |
| --- | --- |
| Rama `delop1` (carpeta `LemacDataLab`) | Room (Entity/DAO/Database), Navigation Compose con rutas, `RegistroFormViewModel` con error por campo, `ResumenErrores` animado |
| Rama `Delop` (carpeta `LemacDataLab-delop1`) | Notificaciones y recordatorios, sincronización con WorkManager, API de prueba en Python, pruebas instrumentadas, `network_security_config` |
| Carpeta `LemacDataLab-delop1` (cambios locales sin subir) | Ícono de la app, README y DomainTest actualizados |
| Carpeta `LemacDataLab-tukitest` | Versión temprana con pantallas separadas (Dashboard por ámbito). Su idea de un panel inicial inspiró «Mi evolución»; el código no se reutilizó porque no tenía persistencia |
| Carpeta `LemacDataLab-ajustado` | Solo tenía la configuración de Android Studio (`.idea`), sin código |

**Código eliminado por no usarse:** `AnimoViewModel`, `PantallaRegistroAnimo`, `RegistroAnimoEntity`, las tres clases `User`, `ExampleUnitTest`, `ExampleInstrumentedTest` y los recursos gráficos sin uso.

## Requerimientos del curso

| Requisito | Estado |
| --- | --- |
| Room: Entity + DAO (insertar, listar, actualizar, eliminar) + Database + Repository | ✅ `data/room/` |
| Retrofit: endpoint GET + JSON + data class + ApiService + ViewModel/StateFlow + Cargando/Datos/Error | ✅ GET `/catalogo`, pestaña «Desde la API» |
| Navegación con NavHost | ✅ |
| Validaciones con mensaje por campo desde el ViewModel | ✅ |
| Animaciones con propósito | ✅ (ver DEFENSA.md §6) |
| Recurso nativo con permisos | ✅ notificaciones + marcador telefónico |
| Pruebas JUnit (mínimo 3, caso válido, inválido/borde, una que falló y se corrigió) | ✅ 21 pruebas, ver PRUEBAS.md |
| APK firmado sin claves en el repositorio | ✅ configuración lista, ver RELEASE.md |

## Respuestas de la contraparte aplicadas

| N° | Definición | Implementación |
| --- | --- | --- |
| 1.1 | Gana la última modificación; un registro por persona, día y ámbito; eliminación lógica | Campo `modificado`, regla en `backend/api.py`, versión descartada en `item_versions`, bloqueo de un 2.º registro del día |
| 1.2 | Mock REST propio con login, consentimiento, CRUD y cambios desde una fecha | `/auth/login`, `/consentimiento`, `/sync`, `/registros?desde=` (docs/API.md) |
| 1.3 | Solo notificaciones locales, texto genérico, privadas en la pantalla de bloqueo, configurables | «Tienes un recordatorio pendiente», `VISIBILITY_PRIVATE`, horario y desactivar |
| 2.1 | Login con usuarios del dataset, logout y consentimiento obligatorio (versión + fecha, «Mis datos») | `ConsentimientoScreen`, tabla `consentimientos`, Perfil → Mis datos |
| 2.2 | Cierre a los 5 min, token en Keystore, registros cifrados, ocultar en recientes | `SesionInactividad`, `KeystoreCifrador`, `setRecentsScreenshotEnabled(false)` |
| 3.1 | Inicio «Mi evolución» + «Registro de hoy» unificado + módulos | `InicioScreen`, ruta `hoy/{paso}` con «Omitir» |
| 3.2 | Escala común 0–4 con número y etiqueta; en Ánimo depresión y elevación separadas | `Escala`, `EscalaField`, gráfico de 2 líneas |
| 3.3 | Valor crítico: se guarda y aparece un aviso no bloqueante con *4141, 600 360 7777, 131 y contacto ficticio | `Reglas.esCritico`, `AlertaCriticaDialog` (ACTION_DIAL) |
| 4.1 | Catálogo base cerrado + «Otro (especificar)» | `SelectConOtro`; el catálogo base no se edita (app y API) |
| 4.2 | Objetivo predefinido en el perfil; el usuario marca cumplido, parcial o no cumplido | `objetivoPredefinido`, `EstadoObjetivo` |
| 4.3 | Sin límite para corregir, conservando la versión anterior y la marca «editado»; eliminación con confirmación | Tabla `registro_versiones`, «Versiones (n)» en el historial |
| 5.1 | «Mi evolución» con un gráfico por ámbito, 7 y 30 días, listado con filtro; un día sin registro ≠ «sin síntomas» | `Evolucion.serieDiaria` devuelve `null` en días sin registro |

**Opcionales no incluidos** (la contraparte los marcó como opcionales): registro con los campos completos de la Carta de Ánimo, PIN o biometría, exportar PDF/CSV, y que el usuario cree sus propias habilidades (sí puede hacerlo el responsable de contenidos).

**Nota:** el documento «Respuestas MVP 2» corresponde a otro caso (gestión documental de RR. HH.) y no aplica a Lemac DataLab.

## Base de datos

Room pasó a la **versión 2**. Como solo hay datos sintéticos, la base se recrea al actualizar (`fallbackToDestructiveMigration`). Si tenías una versión anterior instalada, los registros de prueba se borran una vez.
