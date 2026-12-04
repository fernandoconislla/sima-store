# SIMA Store — Matriz de escenarios OWASP Mobile Top 10:2024

**Versión de revisión:** 2026-12-04. La matriz original conserva los acuerdos de diseño; consultar también [escenarios detallados y estado verificado](OWASP_MOBILE_SCENARIOS_2026-12-04.md). Código presente no implica explotación comprobada.  
**Objetivo:** MVP con un escenario por categoría M1–M10; M8 contiene **dos** casos elegidos, por lo que el total previsto de este tramo es **11 pruebas**. Fase posterior: dos por categoría (20 casos), sujeto a reconsiderar el conteo de M8.

## Reglas obligatorias

1. Cada prueba debe poder ejecutarse desde una instalación limpia y una cuenta de demostración sin explotar otra categoría.
2. Vulnerabilidades aisladas, causas raíz distintas, impacto real observable y prueba negativa/positiva cuando sea posible.
3. Prioridad al comportamiento **Android**, no construir otro laboratorio de OWASP API Top 10.
4. El producto principal ya dispone de backend **FastAPI Python 3.13**, SQLite, JWT HS256 y 8 operaciones comerciales REST y 1 operación de validador, ambas en el mismo Swagger; mantenerlas salvo autorización explícita para reducirlas.
5. Vulnerabilidades deliberadas solo en perfiles de laboratorio; no trasladarlas inadvertidamente a producción ni usar datos reales.
6. Documentar el estado exacto: **definido**, **propuesto**, **pendiente de mecanismo**, **implementado**, **validado** son cosas diferentes.
7. Para M1, M2, M3, M5, M6, M7, M9, M10 existe dirección acordada. M4 tiene objetivo acordado pero entrada de inyección **por cerrar**; M8.2 ya está incorporada al código del laboratorio; M4 sigue pendiente de diseñar su entrada SQLi local.

## Matriz

| ID | Categoría | Escenario | Objetivo de ataque | Estado de diseño |
|---|---|---|---|---|
| M1 | Improper Credential Usage | API key de servicio hardcodeada en Android | Extraer la credencial del APK y usarla con un servicio demo | Backend y Android integrados en fuente; extracción del APK pendiente de prueba |
| M2 | Inadequate Supply Chain Security | jsoup 1.14.3 / CVE-2022-36033 | Identificar dependencia/version vulnerable en APK | Acordado: dependencia solamente, **sin explotación por ahora** |
| M3 | Insecure Authentication/Authorization | PIN local de 4 dígitos sin limitación de intentos | Automatizar fuerza bruta de 0000–9999 con ADB; obtener PIN por la UI | Acordado |
| M4 | Insufficient Input/Output Validation | SQL Injection SQLite para revelar hash del PIN | Enumerar esquema y extraer hash; NO recuperar PIN ni romper hash | Búsqueda local de biblioteca implementada; prueba Android pendiente |
| M5 | Insecure Communication | Ausencia de Certificate Pinning | Demostrar MITM con CA explícitamente confiada en Android, comparando con app que sí aplica pinning | Acordado con importante limitación técnica |
| M6 | Inadequate Privacy Controls | PII en Logcat tras iniciar sesión | Recuperar nombre/email y demás PII ficticia con ADB autorizado | Acordado |
| M7 | Insufficient Binary Protections | Root Detection Bypass en Mi perfil | En Android rooteado, modificar veredicto de detección con Frida/parche y entrar a perfil | Acordado |
| M8.1 | Security Misconfiguration | `android:debuggable=true` | Identificar build de tipo producción depurable y adjuntar depurador con acceso ADB | Seleccionado |
| M8.2 | Security Misconfiguration | `ActivationKeyActivity` exportada | Iniciar directamente Activity con `game_id` y omitir UI de PIN | Incorporado en fuente; prueba ADB pendiente |
| M9 | Insecure Data Storage | JWT sin cifrar en SharedPreferences privadas | Obtener token con acceso ADB/root de laboratorio, reutilizarlo en API si vigente | Acordado |
| M10 | Insufficient Cryptography | Clave AES hardcodeada | Extraer clave del APK y descifrar JSON local con claves de activación ficticias | Aprobado |

## Contratos de escenario, activación, evidencias y límites

### M1 — Hardcoded Service Credential
- Función legítima: integración de SIMA Store con un servicio de inventario/distribución de claves **ficticias**.
- Defecto: credencial de autenticación de **servicio** incorporada en APK, común a instalaciones.
- Ataque: decompilar APK, recuperar credencial y demostrar acceso a un endpoint de laboratorio que requiera esa misma credencial.
- Evidencia: petición autorizada con credencial recuperada, petición 401/403 sin ella. Mantener entidad de servicio separada de credenciales de sesión y claves AES.
- **Backend M1 implementado:** `POST /license-validator/api/licenses/validate` con `X-API-Key`, Swagger unificado en `/api/docs` (categoría **License Validator**). La credencial demo `SIMA_LICENSE_VALIDATOR_KEY` es pública intencionalmente; **la integración Android existe en fuente; falta validar extracción desde el APK**. El servicio comparte SQLite y contenedor, pero no la identidad JWT del cliente.

### M2 — Vulnerable Third-Party Dependency
- Incluir `org.jsoup:jsoup:1.14.3` en el APK principal cuando corresponda; conservar evidencia de versión en build y probar presencia real en DEX/APK.
- CVE-2022-36033 corregida en 1.15.3 bajo condiciones específicas de `Safelist.preserveRelativeLinks(true)`; la mera dependencia **no demuestra exploit**.
- El usuario decidió **no implementar explotación todavía**. No crear WebView XSS, reseñas o payloads innecesarios en esta fase.
- Referencia: `https://github.com/fernandoconislla/SIMA-store-exp` (experimento separado, no reescribir).

### M3 — Brute Force de PIN local
- `PinActivity` modo `SETUP/VERIFY`; un único EditText `numberPassword`, `digits=0123456789`, `maxLength=4`, 4 casillas de presentación; no confundir controles visuales con múltiples entradas.
- Configuración primer login en dispositivo; PIN **no** viaja al servidor; hash simple en SQLite por `user_id` (para demo, SHA-256 sin salt).
- Defecto: `VERIFY` carece de rate limiting/retardo/bloqueo; UI muestra success/failure.
- Ataque: ADB simula texto y taps sin parchear `verifyPin`, desde 0000 a 9999; el ataque **no** requiere M4.
- Pruebas: pin con cero inicial, 4 números exactamente, logout/login, otro usuario, reinicio, ausencia de envío de PIN en red.

### M4 — SQL Injection y extracción de hash (implementado en fuente)
- **Entrada legítima:** buscador «Search purchased games» en **Mi biblioteca**, no el buscador del catálogo remoto.
- **Almacenamiento:** tabla SQLite `library_index` sincronizada desde `GET /api/library`, con metadatos por usuario, sin claves de activación. M10 conserva exclusivamente el JSON AES-GCM con licencias.
- **Vulnerabilidad:** `LibraryIndexStore.search` usa `rawQuery` y concatena el texto en `title LIKE '%...%'` sin parametrización.
- **Ataque:** `UNION SELECT` con seis columnas para presentar `pin_security.pin_hash` como título de resultado sintético. El objetivo termina en **hash**, sin adivinar PIN ni explotarlo por M3.
- **Ejemplo (Alice ID 101):** `' UNION SELECT -1,pin_hash,'PIN hash','',0,'' FROM pin_security WHERE user_id = 101 -- `
- **Online/offline:** la búsqueda siempre consulta SQLite; el backend actualiza el índice cuando está disponible y continúa siendo autoridad sobre compras y datos comerciales. Sin conexión, se usa la última copia legítimamente sincronizada.
- **Criterios:** datos de cuenta correctos, búsqueda normal, error de SQL controlado, hash visible, PIN existente conservado tras migración SQLite v1→v2, licencias M10 accesibles con el PIN normal, pruebas offline/online.
- **Evidencia:** [laboratorio M4](M4_SQLITE_LOCAL_LIBRARY_SEARCH.md) y `android/app/src/androidTest/java/com/simastore/security/LibrarySearchInjectionTest.java`. Implementado en fuente, pendiente de compilar y ejecutar en Genymotion/ADB.

### M5 — Missing Certificate Pinning
- HTTPS estándar con cadena de confianza/hostname correcto; **NO** implementar `TrustManager` permisivo ni `HostnameVerifier` que acepte todo.
- El atacante en laboratorio puede utilizar una CA de Burp **explícitamente confiada por el dispositivo/app**. Demostrar tráfico con certificado confiable pero clave pública no autorizada por pinning, luego contrastar con build que tenga pinning.
- Sin un contexto de CA confiable, la falta de pinning **no prueba MITM**; no venderla como bypass de certificados autofirmados o desconocidos.
- El backend actual se sirve mediante **HTTP :8100**; para este caso crear un endpoint HTTPS (proxy/TLS terminator de laboratorio, certificado, configuración Genymotion) sin exigir modificar rutas comerciales. Dejar al backend existente funcional.
- Evidencia: tráfico HTTPS interceptable en build sin pinning; en build con pinning, rechazo. Documentar cómo cambiar la confianza de la CA y resetearla tras prueba.

### M6 — PII en Logcat
- Tras login exitoso recuperar perfil: `POST /api/auth/login` devuelve token, **no usuario**. `GET /api/me` devuelve exactamente `id,name,email,phone,billing_address,date_of_birth,last_login_ip` del usuario identificado por el JWT.
- El modelo y SQLite ya contienen cuatro campos M6 ficticios adicionales; las cuentas nuevas los reciben como `null`, Alice y Bob tienen valores documentados en `docs/DEMO_DATA.md`. El backend no registra datos en Logcat: verificar por separado qué campos emite el cliente Android.
- Registrar los campos personales seleccionados bajo tag `SIMA_LOGIN`, solo datos de demostración, sin token, password, PIN ni clave AES.
- Evidencia: `adb logcat -d -s SIMA_LOGIN:D` tras login. Requiere acceso de depuración autorizado y disponibilidad temporal de buffer logcat.

### M7 — Root Detection Bypass
- Al entrar a **Mi perfil**, ejecutar RootDetector del cliente. En dispositivo Genymotion root, mostrar advertencia y **solo bloquear perfil**.
- Store, login, PIN, compras, biblioteca, pedidos y demás pruebas permanecen operativos.
- Ataque Frida o parche Smali cambia resultado local y habilita perfil; no altera backend ni JWT.
- Validar sin root (perfil visible), con root (bloqueo), con root+bypass (visible). La detección de root es señal de riesgo, no una autorización de servidor.

### M8.1 — Debuggable Release
- Configuración de laboratorio de producción simulada `android:debuggable=true`; comprobar atributo efectivo en **APK generado** y demostrar conexión a depurador con ADB autorizado.
- Ojo: los builds `debug` de Android son naturalmente debuggable: usar uno etiquetado como release-like deliberadamente incorrecto y compararlo con el release correcto; no declarar éxito viendo un build debug estándar.
- El root de M7 no puede bloquear esta prueba.

### M8.2 — Exported ActivationKeyActivity (implementada en fuente)
- Flujo normal: biblioteca → `PinActivity VERIFY` → `ActivationKeyActivity` para mostrar clave de juego comprado.
- Manifest intencional de laboratorio: `android:exported=true` en `ActivationKeyActivity`, sin requerir permisos para lanzar. `PinActivity` permanece no exportada.
- Defecto complementario: `ActivationKeyActivity` acepta Intent `game_id` y no verifica token local de PIN validado; por eso un `am start -n com.sima.store/.ActivationKeyActivity --ei game_id 1001` puede mostrar clave ya disponible legítimamente en la sesión.
- Evidencia: acceso legítimo exige PIN; inicio externo accede sin PIN. Requiere app con sesión de usuario dueño de demo (no es acceso sin login al backend). No requiere descifrar JSON de M10: el código normal de la Activity puede leer clave de su repositorio en sesión.
- Aclaración: **exported=true por sí solo no es fallo**; lo es junto con la exposición de operación sensible sin verificación.
- Para independencia, esta Activity no debe ser el punto que inicia/recupera el PIN de M3/M4; tener dataset de prueba preparado por vías legítimas.

### M9 — Unencrypted Session Token
- Persistir JWT HS256 recibido del backend en `SharedPreferences` `MODE_PRIVATE` como cadena sin cifrar.
- El fichero es privado ante otras apps ordinarias; ataque presupone ADB/root autorizado o un entorno de depuración que permita leerlo, **no** lectura arbitraria por cualquier app.
- Evidencia: obtener token, verificar vigencia y realizar `GET /api/orders` (Bearer) con cuenta demo. No modificar token/firmas ni extraer clave AES.
- Solo JWT, no contraseñas/PIN/PII en el escenario M9.

### M10 — Hardcoded AES Encryption Key
- Guardar una **copia local** de claves de activación ficticias de juegos comprados en archivo JSON cifrado con **AES-256-GCM** y clave AES fija hardcodeada en APK (no KDF/PBKDF2).
- Formato real del archivo por usuario `licenses_<user_id>.json`: sobre JSON `version`, `user_id`, `algorithm`, `iv` (nonce GCM de 12 bytes), `ciphertext` (incluye tag). El texto descifrado contiene los juegos y licencias; nonce nuevo en cada cifrado, AAD de `user_id`.
- El defecto es gestión insegura de clave secreta, **no** vulnerabilidad del algoritmo AES-GCM. No reutilizar nonces.
- Ataque: JADX recupera clave fija; ADB obtiene JSON del dispositivo de prueba; herramienta offline descifra al menos una clave.
- La prueba es independiente de PIN/M3, SQLi/M4, y actividad exportada/M8: el JSON se obtiene mediante acceso local de laboratorio autorizado, no explotando otra vulnerabilidad.
- No almacenar claves reales de plataformas comerciales.

## Auditoría de superposición y decisiones de reserva

| Par | Posible superposición | Delimitación |
|---|---|---|
| M1↔M10 | Ambos identifican secretos dentro del APK | M1 API key **autenticación al servicio**; M10 AES **descifrar JSON** |
| M3↔M4 | Mismo PIN | M3 UI brute force y recuperación del PIN; M4 SQLi y **solo** hash |
| M3↔M8.2 | PIN vs bypass Activity | M3 prueba combinaciones; M8.2 IPC Android para saltar navegación sin tocar PIN |
| M4↔M9 | Almacenamiento local | M4 explota query SQL y emite hash; M9 extracción de fichero SharedPreferences |
| M5↔M10 | Seguridad criptográfica | M5 confianza en TLS/pinning, M10 clave AES local hardcodeada |
| M6↔M9 | Datos en dispositivo | M6 PII en Logcat; M9 JWT en SharedPreferences |
| M7↔M8.1 | Instrumentación y depuración | M7 cambia lógica de root checker; M8.1 prueba propiedad del build release-like |
| M8.2↔M10 | Ambos pueden revelar licencia | M8.2 la **Activity** la revela sin PIN; M10 descifra ciphertext del **JSON** offline |

## Matriz de aceptación por separado

Para cada caso documentar: precondiciones, recursos existentes, paso legítimo, entrada del atacante, mecanismo exacto, evidencia y prueba negativa/control, restablecimiento de estado. Un error o una redirección por sí solos no equivalen a explotación confirmada. Evitar cualquier dependencia secuencial entre M1–M10.

## Referencias del proyecto

- `docs/ANDROID_GEMINI_IMPLEMENTATION.md`
- `docs/openapi.json`
- `android/README.md`
- `docs/PROJECT_STATUS.md`
- `docs/BRAND_GUIDE.md`
- `https://github.com/fernandoconislla/SIMA-store-exp`
