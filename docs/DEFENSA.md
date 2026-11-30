# Guía de defensa — Evaluación Parcial 3 / EFT

Mapa de **dónde está cada cosa** según los indicadores de la rúbrica oficial. Ruta base del código: `app/src/main/java/com/losk/lemacdatalab/`.

## 1. Entorno (abrir y ejecutar)
Abrir la carpeta del proyecto → Gradle Sync → ▶ Run. Usuario `demo` / `Demo12345!`. Si algo falla: **Build** y leer el primer error real; en ejecución, **Logcat** filtrando por `com.losk.lemacdatalab`.

## 2. Arquitectura MVVM (IE 2.2.1 · 22 % y IE 2.3.2 · 7 %)

```
Pantalla (ui/screens)  →  evento  →  ViewModel  →  Repository  →  LemacDatabase  →  DAO  →  Room/SQLite
                                     (StateFlow) ←  estado nuevo  ←  ...
```

- **Model**: `model/Domain.kt` (data class `Registro`, `Objetivo`, `Recurso`), `model/Validaciones.kt`, `model/Reglas.kt`.
- **ViewModel**: `viewmodel/AppViewModel.kt` (estado global y acciones), `viewmodel/RegistroFormViewModel.kt` (formulario), `viewmodel/CatalogoViewModel.kt` (GET con Retrofit).
- **Repository**: `data/LemacRepository.kt`, la única puerta a los datos (Room, API y preferencias).
- **Screens/Composables**: `ui/screens/*`, componentes reutilizables en `ui/components/` (`EscalaField`, `SelectConOtro`, `GraficoLineas`, `AlertaCriticaDialog`, `MensajeError`, `ResumenErrores`).
- **¿Por qué MVVM?** La pantalla solo dibuja y envía eventos. Las reglas se prueban con JUnit sin emulador y se pueden cambiar sin tocar la interfaz.

## 3. Diseño y navegación (IE 2.1.2 · 7 %)
- `ui/navigation/Rutas.kt` define las rutas; `ui/LemacApp.kt` tiene el `NavHost`, la barra inferior y el back stack.
- Flujo: Login → Consentimiento → **Mi evolución** (inicio) → Registro de hoy (`hoy/{paso}`) / módulo (`registro/{ambito}?id=`) / Historial / Recursos / Perfil → Objetivo.
- Se navega con el **ID** del registro, no con su posición en la lista.

## 4. Formularios y validaciones (IE 2.1.1 · 20 %)
- Reglas: `model/Validaciones.kt` → `registroCampos()` devuelve **un mensaje por campo**.
- Flujo: el usuario pulsa Guardar → `RegistroFormViewModel.intentarGuardar()` → valida → publica `errores` en el estado → la pantalla muestra `isError`/`supportingText` y `MensajeError` bajo cada campo, más `ResumenErrores` animado arriba.
- La capa de datos vuelve a validar antes de guardar (`LemacDatabase.guardarRegistro`): no se guarda nada inválido.
- Reglas propias del caso: escala **0 a 4**; en Ánimo, depresión y elevación obligatorias; horas de sueño de 0 a 24; «Otro» obliga a especificar; un solo registro por día y ámbito; fecha no futura; nota hasta 1000 caracteres.

## 5. Estado y estructuras de control (IE 2.2.2 · 7 %)
- `StateFlow` + `collectAsStateWithLifecycle()`: `AppViewModel.state`, `RegistroFormViewModel.state` y `CatalogoViewModel.state`.
- `when` sobre `CatalogoUiState` (Cargando/Datos/Error) en `RecursosScreen`; `when (ambito)` en `RegistroScreen` dibuja campos distintos por ámbito; `if` en `Reglas.esCritico`.

## 6. Animaciones (con propósito)
- `ResumenErrores`: aparece y se pliega (`AnimatedVisibility`) cuando cambia el estado del formulario.
- `SelectConOtro`: el campo «Especifica» aparece al elegir «Otro».
- Transición del formulario (desliza desde abajo) y de los pasos de «Registro de hoy» (desliza a la izquierda) en `LemacApp.kt`.
- Barra de avance del objetivo con `animateFloatAsState` (`ObjetivosScreen`).

## 7. Persistencia local Room (IE 2.3.1 · 18 %)
- **Entity**: `data/room/Entidades.kt` (`RegistroEntity`, `RegistroVersionEntity`, `ConsentimientoEntity`, `ObjetivoEntity`, `RecursoEntity`, `CuentaEntity`).
- **DAO**: `data/room/Daos.kt`. CRUD de `RegistroDao`: `insertar` (Create), `listar`/`buscar` (Read), `actualizar` (Update), `marcarEliminado` (Delete lógico).
- **Database**: `data/room/AppDatabase.kt` (versión 2).
- **Sigue un dato desde Guardar**: `RegistroScreen` (botón) → `RegistroFormViewModel.intentarGuardar()` → `AppViewModel.guardar()` (`viewModelScope.launch`) → `LemacRepository.guardar()` (`withContext(Dispatchers.IO)`) → `LemacDatabase.guardarRegistro()` → `RegistroDao.insertar()` o `actualizar()` → SQLite.
- **Recuperar**: `RegistroDao.listar()` → `LemacDatabase.registros()` (descifra) → `LemacRepository.refrescar()` → `StateFlow` → Compose se redibuja.
- **Prueba de persistencia**: guardar → cerrar la app por completo → volver a abrir → el registro sigue ahí (si pasaron más de 5 minutos, pedirá reingresar).
- **Trazabilidad**: al corregir, la versión anterior se guarda en `registro_versiones` y el registro muestra «editado».

## 8. Recurso nativo (IE 2.4.1 · 7 % y IE 2.4.2 · 12 %)
La contraparte indicó que **no se requiere cámara, ubicación ni micrófono**. Usamos:
- **Notificaciones locales + AlarmManager** (`notifications/ReminderScheduler.kt`): permiso `POST_NOTIFICATIONS` en el Manifest y pedido en tiempo de ejecución en `PerfilScreen` (`rememberLauncherForActivityResult(RequestPermission())`).
  - **Si se niega:** se muestra «No se activó el recordatorio…» y el botón «Abrir ajustes de notificaciones».
  - Texto siempre genérico («Tienes un recordatorio pendiente») y visibilidad privada en la pantalla de bloqueo.
  - **Cómo llega a Compose:** el resultado del launcher se convierte en estado (`localError` o `vm.recordatorio`), y al tocar la notificación `MainActivity` recibe el ámbito y `LemacApp` navega al formulario.
- **Marcador telefónico** (`ui/components/AlertaCritica.kt`): `Intent.ACTION_DIAL` abre el marcador con *4141, 600 360 7777 o 131. No necesita permiso de llamada y la app nunca llama sola.
- **Android Keystore** (`data/security/CifradoLocal.kt`): cifra el token y los textos de los registros.

## 9. Integración REST con Retrofit
Ver [API.md](API.md). Flujo: `RecursosScreen` → `CatalogoViewModel` → `LemacRepository.catalogoRemoto()` → `CatalogoApiService` (`@GET("catalogo")`) → JSON → `RecursoDto` → `Recurso`. Para mostrar el estado Error, apaga `backend/api.py`.

## 10. Reglas de la contraparte (para explicar con seguridad)
| Regla | Dónde |
| --- | --- |
| Escala 0–4 con número y etiqueta | `model/Reglas.kt` (`Escala`), `ui/components/FormComponents.kt` (`EscalaField`) |
| Depresión y elevación separadas, gráfico de 2 líneas (−4 a +4) | `RegistroScreen` (`CamposAnimo`), `Evolucion.serieAnimo`, `InicioScreen` |
| Valor crítico → aviso no bloqueante | `Reglas.esCritico`, `AppViewModel.guardar`, `AlertaCriticaDialog` |
| Consentimiento obligatorio, versión y fecha en «Mis datos» | `ConsentimientoScreen`, `ConsentimientoEntity`, `PerfilScreen` |
| Cierre a los 5 minutos sin uso, token en Keystore | `session/SesionInactividad.kt`, `MainActivity`, `LemacRepository` |
| «Mi evolución» + «Registro de hoy» + módulos | `InicioScreen`, ruta `hoy/{paso}` en `LemacApp` |
| Catálogo cerrado + «Otro (especificar)» | `SelectConOtro`, `Catalogo`, `Validaciones.esCatalogoBase` |
| Objetivo predefinido y estado diario | `CatalogoInicial.objetivoPredefinido`, `EstadoObjetivo`, `ObjetivosScreen` |
| Edición con versión anterior y borrado lógico | `LemacDatabase.guardarRegistro`, `RegistroDao.marcarEliminado` |
| Gana la última modificación | `backend/api.py` (`sync`) |
| Día sin registro ≠ «sin síntomas» | `Evolucion.serieDiaria` (devuelve `null`) |

## 11. Modificaciones en vivo para practicar (sin IA)
1. **Validación**: en `Validaciones.registroCampos`, haz que el contexto exija al menos 5 caracteres (`r.contexto.trim().length < 5`) y agrega su mensaje.
2. **Campo nuevo**: agrega `lugar` a `RegistroFormState`, su evento `onLugar` y un `OutlinedTextField` en `CamposAnimo`.
3. **Componente**: crea en `ui/components/` una `TarjetaResumen(titulo, valor)` y úsala en `InicioScreen`.
4. **Animación**: envuelve la tarjeta «Registro de hoy» en `AnimatedVisibility(visible = hechosHoy.size < 4)`.
5. **Room**: agrega a `RegistroDao` `@Query("SELECT * FROM registros WHERE owner = :owner AND ambito = :ambito AND eliminado = 0 ORDER BY fecha DESC") fun porAmbito(owner: String, ambito: String): List<RegistroEntity>`.
6. **Orden**: cambia `ORDER BY fecha DESC` por `ASC` en `listar` y explica el efecto.
7. **Estado**: agrega un `Boolean` `mostrarNotas` en `HistorialScreen` con un `Switch` que oculte las notas.
8. **Recurso nativo**: cambia el texto que aparece al rechazar el permiso de notificaciones en `PerfilScreen`.
9. **Regla de negocio**: cambia el umbral de sueño crítico (`Reglas.SUENO_CRITICO`) y ejecuta las pruebas para ver cuál falla.

## 12. GitHub
Muestra tus commits con `git log --author="<tu nombre>" --oneline`. Usa mensajes descriptivos («Agrega validación de horas de sueño»), no «cambios» ni «final final».
