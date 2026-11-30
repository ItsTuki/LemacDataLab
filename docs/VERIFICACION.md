# Verificación de la versión Final

Fecha: 22 de noviembre de 2026 · versión 1.2-final (versionCode 3) · paquete `com.losk.lemacdatalab`.

| Comprobación | Resultado |
| --- | --- |
| Compilación limpia `assembleDebug` | Correcta |
| Compilación de pruebas de emulador `assembleDebugAndroidTest` | Correcta |
| `assembleRelease` + firma con keystore de prueba (`apksigner verify`) | Correcta (la clave de prueba no se incluye) |
| Lint `lintDebug` | 0 errores (solo advertencias de versiones y estilo) |
| Pruebas JUnit `testDebugUnitTest` | 21 aprobadas, 0 fallos |
| Pruebas de la API `python -m unittest test_api` | 15 aprobadas, 0 fallos |
| Pruebas en emulador `connectedDebugAndroidTest` | **Pendiente:** compilan, pero deben ejecutarse en un emulador o teléfono |

Antes de la defensa: ejecuta la app en Android Studio, recorre el flujo completo y corre `connectedDebugAndroidTest` con la API encendida.
