# SIMA Store — integración de laboratorios Android

**Fecha:** 2026-12-04. **Base:** cliente Java/XML recibido en SIMAStore.zip, namespace `com.simastore`, minSdk 26, compile/target 37.

## Funcionalidad y escenarios incorporados a esta versión de fuente

| Área | Cambios realizados | Validación disponible |
|---|---|---|
| M2 | Dependencia `org.jsoup:jsoup:1.14.3` añadida a Gradle (sin explotación) | Confirmación de declaración; resolución APK requiere Android Studio |
| M3 | PIN de 4 dígitos con SHA-256 local sin rate limit preexistente | Sin cambios al verificador |
| M5 | HTTPS ya aceptado por ServerConfigStore; configuración de confianza de CA de usuario en builds depurables para prueba con Burp, **sin** TrustManager permisivo ni pinning | Prueba MITM pendiente con proxy TLS real |
| M6 | `Log.d("SIMA_LOGIN", ...)` con id/nombre/email ficticios después de `/api/me` al autenticar | Inspección de código; prueba adb logcat pendiente |
| M7 | `RootDetector.isRooted()` bloquea **únicamente** la pantalla Mi perfil; bypass por instrumento/parche local posible | Prueba con Genymotion/Frida pendiente |
| M8.1 | `release.isDebuggable=true` intencional para build release-like | Debe compilarse e inspeccionar manifest del APK |
| M8.2 | `ActivationKeyActivity` exportada, admite entrada por `game_id` sin verificar PIN, resuelve solo claves en caché cifrada del usuario con sesión | Prueba ADB pendiente; requiere sincronización normal de licencias, no otra explotación |
| M9 | JWT sin cifrar en SharedPreferences, comportamiento existente | Sin cambio; verificación práctica pendiente |
| M10 | Frase fija `SIMA-Store-Secret-Key` + SHA-256 → clave AES de 32 bytes; GCM nonce aleatorio 12 B, tag 128 bits, AAD `user_id`. Copia cifrada local por usuario | Verificación del formato con Python; ejecución real Android pendiente |
| API | JWT opcional añadido al catálogo y detalle al estar autenticado; moneda de precios se presenta según contrato Swagger (`USD`) | Inspección estática; prueba API pendiente |

### M10: flujo implementado

- Login: después de obtener JWT y `/api/me`, se solicita `/api/library` para sincronizar en segundo plano.
- Compra exitosa: se solicita la biblioteca actualizada para sincronización.
- Biblioteca: cada respuesta exitosa reemplaza atómicamente la copia local cifrada correspondiente a su usuario; en error de red mantiene la anterior.
- Archivo: `/data/user/0/com.simastore/files/licenses_<user_id>.json`; JSON externo contiene `version`, `user_id`, `algorithm`, `iv`, `ciphertext`. El ciphertext incluye la etiqueta de autenticación GCM. Los datos descifrados incluyen los juegos y sus claves de activación ficticias.
- `PinActivity` continúa siendo el paso normal para visualizar las licencias; `ActivationKeyActivity` obtiene la licencia de caché local en segundo plano, **no desde extras de Intent**. M8.2 puede invocarse externamente con `--ei extra_game_id 1001` y una sesión demo ya iniciada. La Activity deliberadamente **no** valida el PIN para demostrar el fallo.
- Para extraer fichero en laboratorio, usar un dispositivo Genymotion rooteado/ADB autorizado. Ejemplo de comando: `adb shell su -c 'cat /data/user/0/com.simastore/files/licenses_101.json' > licenses_101.json` (la disponibilidad y sintaxis de `su` dependen de la imagen).
- Descifrado: `python3 labs/m10/decrypt_licenses.py licenses_101.json` tras instalar `cryptography`.
- No usar el PIN para derivar la clave; no compartir la clave de API M1. El hash SHA-256 de una frase pública **no** la convierte en una clave secreta fuerte.

### Pendientes que no se declaran implementados

- **M1:** servicio de inventario y verificación real de API Key hardcodeada. No introducir ruta sin modelo, Swagger y tests correspondientes.
- **M4:** SQLi local con ruta de entrada legítima y salida del hash; la búsqueda actual es remota y el PIN SQLite usa parámetros.
- **M5:** despliegue HTTPS/TLS y comparación operativa con build dotado de pinning. Ausencia de pinning por sí sola no implica fallo de la validación TLS.
- **M2:** comprobar con JADX que jsoup queda efectivamente en DEX; no se atribuye explotación CVE.
- **Pruebas:** construcción Gradle/Android Studio y pruebas de emulador no ejecutadas en este entorno. No se marca ningún escenario como validado extremo a extremo.

### Sin alteración de Swagger

`/api/library` ya devuelve `license_key`; todos los cambios aquí son Android y mantienen los 8 endpoints existentes. Para cambiar el backend en el futuro: actualizar FastAPI + Pydantic + tests + `docs/openapi.json` **en el mismo commit**.

### Identidad visual

No se cambiaron layouts, recursos de logo, colores ni la paleta aprobada (`#10131B`, `#2672E8`, `#FFFFFF`, `#886AFF`). Los nuevos avisos se muestran en componentes ya existentes.
