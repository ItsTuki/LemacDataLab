# Pruebas unitarias (JUnit) — semana 14

Ubicación: `app/src/test/java/com/losk/lemacdatalab/`. Son pruebas locales: no necesitan emulador.

**Ejecutar en Android Studio:** clic derecho en la carpeta `test` → *Run 'Tests in lemacdatalab'*, o el triángulo verde junto a cada `@Test`.
**Ejecutar por consola:** `.\gradlew.bat :app:testDebugUnitTest`. El reporte queda en `app/build/reports/tests/testDebugUnitTest/index.html` y sirve como evidencia.

Resultado actual: **21 pruebas, 0 fallos** (DomainTest 8 · ReglasContraparteTest 9 · SesionYApiTest 4).

Cada prueba sigue la estructura **entrada conocida → ejecución de la función → resultado esperado → assert**.

## Pruebas principales para explicar

| Prueba | Función probada | Entrada | Resultado esperado | Qué comprueba el assert | Por qué importa |
| --- | --- | --- | --- | --- | --- |
| `escalaAceptaDeCeroACuatro` | `Escala.esValido` | 0, 4, 5, −1 | true, true, false, false | Que los bordes de la escala son 0 y 4 | La contraparte exige la escala común 0 a 4 |
| `ceroEsUnValorValidoYNoUnCampoVacio` | `Validaciones.registroCampos` | Ánimo con depresión 0 y elevación 0 | Mapa de errores vacío | Que 0 = «sin síntomas» no se toma como campo vacío | Era justamente el error de la regla antigua |
| `cravingSeveroEsCritico` | `Reglas.esCritico` | Adicciones, intensidad 4 y luego 3 | true y false | Que solo la severidad 4 dispara el aviso | Define cuándo se muestra el aviso de apoyo con *4141, 600 360 7777 y 131 |
| `animoEsCriticoPorSuenoRiesgoOElevacion` | `Reglas.esCritico` | Sueño 2 h, sueño 3 h, alto riesgo, elevación 4 | true, **false (borde)**, true, true | El borde «menos de 3 horas» | Criterios de alerta de la Carta de Ánimo |
| `diaSinRegistroNoSeMuestraComoSinSintomas` | `Evolucion.serieDiaria` | Registros hace 2 días (0) y hoy (3) | `[0, null, 3]` | Que el día sin registro es `null` y no `0` | Regla 5.1: un día sin registro nunca se muestra como «sin síntomas» |
| `opcionOtroDebeEspecificarse` | `Validaciones` + `Catalogo` | «Otro (especificar)» sin texto y con «Caminar» | Error en `estrategia`; luego `"Otro: Caminar"` válido | Que «Otro» obliga a escribir cuál | Catálogo cerrado + «Otro» obligatorio (4.1) |
| `sesionVenceALosCincoMinutos` | `SesionInactividad.vencida` | 4 min, 5 min − 1 ms, 5 min | false, false, true | El borde exacto de los 5 minutos | Cierre automático por inactividad (2.2) |
| `datoInvalidoDeLaApiSeDescartaSinRomperLaApp` | `RecursoDto.aDominio` | JSON con ámbito «DEPORTES» o sin título | null | Que un dato malo de la API se descarta | Procesamiento seguro de la respuesta de Retrofit |

Casos cubiertos: **válidos** (registro completo de cada ámbito, «Otro: Caminar»), **inválidos** (campo vacío, intensidad sin elegir, sueño de 30 h) y **de borde** (0 y 4, 3 horas de sueño, 5 minutos menos 1 ms).

## La prueba que falló y cómo se corrigió

**Qué pasó.** Al aplicar las respuestas de la contraparte cambiamos la escala de 1–5 a **0–4** y agregamos la **elevación** obligatoria en Ánimo. Al ejecutar las pruebas que ya teníamos, **2 de 6 fallaron**:

```
todosLosModulosValidanDatos
  java.lang.AssertionError: expected null, but was:<Selecciona la elevación de 0 a 4.>
validacionDevuelveUnMensajePorCampo
  java.lang.AssertionError: expected:<[categoria]> but was:<[categoria, elevacion]>
```

**Por qué.** El registro de ejemplo de Ánimo que usaban las pruebas no traía elevación. Además, una aserción daba por hecho que `intensidad = 0` era inválida, y con la escala nueva 0 significa «sin síntomas» y es válido.

**Qué se modificó.**
1. La regla pasó de `intensidad !in 1..5` a `!Escala.esValido(intensidad)` (0 a 4), y «sin elegir» se representa con `Escala.SIN_SELECCION = -1` en vez de 0.
2. Se actualizó el registro de ejemplo de las pruebas (ahora trae `elevacion = 1`) y la aserción usa `SIN_SELECCION` para el caso inválido.
3. Se agregó `ceroEsUnValorValidoYNoUnCampoVacio` para que este error no vuelva.

**Para demostrarlo en clase:** en `model/Validaciones.kt` (línea 22) cambia `if (!Escala.esValido(r.intensidad))` por `if (r.intensidad !in 1..5)` y ejecuta las pruebas. Falla `ceroEsUnValorValidoYNoUnCampoVacio` con `AssertionError`, porque el 0 vuelve a rechazarse (lo comprobamos así). Vuelve a dejar la regla original y todo pasa a verde.

## Pruebas instrumentadas (emulador)

En `app/src/androidTest/`: `PersistenceTest` (CRUD en Room, versiones al editar, un registro por día, objetivo predefinido, consentimiento), `AppFlowTest` (flujo «Registro de hoy» en la interfaz), `ReminderTest` (notificación genérica y privada) y `SyncIntegrationTest` (sincronización real con la API encendida). Se ejecutan con `.\gradlew.bat :app:connectedDebugAndroidTest`.

## Backend

`cd backend` y `python -m unittest -v test_api`: **15 pruebas OK**, entre ellas «gana la última modificación», GET `/catalogo`, consentimiento y cambios desde una fecha.
