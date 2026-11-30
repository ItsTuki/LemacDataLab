# APK firmado (release) — semana 15

## 1. Antes de firmar (checklist de estabilización)

- [ ] Gradle Sync sin errores y ▶ Run funcionando en debug.
- [ ] `.\gradlew.bat :app:testDebugUnitTest` en verde (21 pruebas).
- [ ] Probado: login → consentimiento → Registro de hoy → Mi evolución → historial (corregir / eliminar) → cerrar la app → volver a abrir.
- [ ] La API de prueba responde y la pestaña **Recursos → Desde la API** muestra Cargando → Datos (y Error con la API apagada).
- [ ] Recordatorio: aceptar y también rechazar el permiso de notificaciones.

## 2. Crear el keystore (una sola vez)

**Build → Generate Signed App Bundle or APK → APK → Create new…**

- Key store path: guárdalo **fuera del proyecto**, por ejemplo `C:\Users\tuki\keystores\lemacdatalab-release.jks`.
- Alias: `appRelease` (es el nombre de la clave dentro del keystore; no es el nombre del APK ni del paquete).
- Validez: 25 años o más.
- Anota las contraseñas en un lugar seguro. Si pierdes el keystore, no podrás actualizar una app ya instalada.

## 3. Generar el APK release

Elige **release** en el asistente y pulsa Create. El archivo queda en `app/build/outputs/apk/release/app-release.apk`.

**Alternativa por Gradle:** copia `keystore.properties.example` como `keystore.properties`, completa la ruta y las contraseñas, y ejecuta `.\gradlew.bat :app:assembleRelease`. Ese archivo y los `.jks` están en `.gitignore`: **nunca se suben a GitHub**.

## 4. Instalar y probar fuera de Android Studio

```powershell
adb uninstall com.losk.lemacdatalab        # solo si está instalada la versión debug (firma distinta)
adb install app\build\outputs\apk\release\app-release.apk
```

Al desinstalar la versión debug se borran los datos locales de prueba. Abre la app desde el ícono, no con ▶ Run, y repite el checklist del punto 1.

## 5. Datos de la versión

`applicationId = com.losk.lemacdatalab` · `versionCode = 3` · `versionName = 1.2-final`. Para una corrección posterior sube el `versionCode` a 4 y firma con la **misma** clave.

**Red en release:** dentro del emulador, `10.0.2.2` apunta a tu computador; en un teléfono usa `adb reverse tcp:8080 tcp:8080` y `http://127.0.0.1:8080`. El HTTP sin cifrar solo está permitido para esos hosts locales (`network_security_config.xml`); un servidor remoto debe usar HTTPS.
