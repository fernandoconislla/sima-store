# SIMA Store — Escenarios de laboratorio OWASP Mobile Top 10:2024

**Consolidación:** 4 de diciembre de 2026. **Repositorio:** fernandoconislla/sima-store, rama main. **Objeto:** definición detallada de las 11 pruebas de M1 a M10 (M8 contiene dos casos). **Estado:** revisión estática del código fuente publicado, NO certificado de compilación APK o explotación realizada en dispositivo.

## Arquitectura y reglas generales

- Aplicación Android nativa Java + XML; paquete y applicationId: com.simastore. Código: android/app/src/main/. minSdk 26; compileSdk y targetSdk 37.
- Backend FastAPI/Python 3.13, SQLite, un contenedor Docker, puerto 8100, sin inicio automático (restart: "no"). Swagger único: http://localhost:8100/api/docs (nueve operaciones: ocho comerciales y validador M1).
- Tienda de claves de activación **ficticias**, precios USD. Usuarios de prueba Alice (ID 101) y Bob (ID 102). No utilizar licencias comerciales genuinas.
- Cada reto funciona de manera independiente, mediante estado de prueba legítimamente preparado. No depender de explotar otro escenario. Separar mecanismos: JWT, PIN, API key del validador y clave AES.
- Estados usados aquí: **implementado en fuente** (código escrito); **parcial** (falta infraestructura, comportamiento o integración); **pendiente de diseño**; **validado en APK/dispositivo** (solo si existen evidencias concretas). Ningún caso ha sido acreditado aquí como validado end-to-end.
- Una futura modificación del contrato REST debe sincronizar FastAPI, modelos, tests, Swagger y docs/openapi.json. Los cambios exclusivamente Android no justifican alterar endpoints.

## Matriz de alcance

| Caso | Categoría | Mecanismo | Estado de fuente | Validación pendiente |
|---|---|---|---|---|
| M1 | Improper Credential Usage | API key de validador dentro del APK | Implementado Android y backend | Recuperar key del APK, petición externa |
| M2 | Inadequate Supply Chain Security | jsoup 1.14.3 vulnerable | Declarado Gradle | Inspección en APK/DEX; sin explotación CVE |
| M3 | Insecure Authentication/Authorization | PIN local de 4 cifras sin limitación de intentos | Implementado | Brute force real mediante UI/ADB |
| M4 | Insufficient Input/Output Validation | SQLi en búsqueda SQLite de biblioteca para obtener hash del PIN | **Implementado en fuente** | Validar UNION SELECT en APK/Genymotion |
| M5 | Insecure Communication | HTTPS correcto sin certificate pinning | Preparación parcial | TLS real y prueba MITM/comparativa |
| M6 | Inadequate Privacy Controls | Datos personales de demostración en Logcat | Implementado | Extraer Logcat tras login |
| M7 | Insufficient Binary Protections | Root detection local en Mi perfil | Implementado | Prueba root/no root/bypass |
| M8.1 | Security Misconfiguration | Build release-like debuggable | Configurado | Compilación y manifest final |
| M8.2 | Security Misconfiguration | Activity exportada permite saltar PIN | Implementado | Invocación ADB con sesión válida |
| M9 | Insecure Data Storage | JWT claro en preferencias privadas | Implementado | Extracción y reutilización |
| M10 | Insufficient Cryptography | Frase AES fija recuperable del APK | Implementado | Descifrado offline con fichero de dispositivo |

## M1 — Improper Credential Usage

**Funcionalidad legítima.** Biblioteca → Ver clave, con PIN según el flujo habitual → pantalla de clave de activación → botón «Validar licencia». Esta acción comprueba contra la base SQLite del backend si una licencia ficticia corresponde al juego. No activa ni canjea una clave.

**Vulnerabilidad intencional.** La clase android/app/src/main/java/com/simastore/security/LabServiceCredential.java contiene la constante SIMA_LICENSE_VALIDATOR_KEY. ApiClient.validateLicense() la envía como cabecera X-API-Key. Se reutiliza entre instalaciones; no es JWT de usuario ni frase AES.

**Contrato de red.** POST /license-validator/api/licenses/validate con JSON de game_id y license_key; la respuesta tiene valid, game_id y game_title. Sin API key: HTTP 401; incorrecta: HTTP 403; válida pero licencia inexistente: HTTP 200 y valid=false; existente para ese juego: HTTP 200 y valid=true. Misma FastAPI, misma SQLite y mismo Swagger; no hay segundo puerto ni contenedor.

**Ataque esperado.** Analizar APK de laboratorio en JADX, obtener la clave y realizar solicitud independiente desde Kali sin autenticar una cuenta de SIMA Store. **Evidencias:** cadena localizada en APK, petición válida y controles 401/403. **Estado:** integración y backend presentes; explotación desde APK aún no validada.

## M2 — Inadequate Supply Chain Security

**Función.** Una dependencia Java incorporada a la aplicación. **Defecto:** org.jsoup:jsoup:1.14.3, versión vulnerable asociada a CVE-2022-36033, declarada en android/app/build.gradle.kts. La versión corregida usada como comparación en el experimento separado es 1.15.3.

**Ataque/actividad prevista por ahora.** Identificar componente y versión mediante Gradle, SBOM o ingeniería inversa; comprobar presencia efectiva en el APK/DEX. **No** afirmar explotación solo por una dependencia declarada. La falla depende de condiciones específicas de uso, como preserveRelativeLinks(true) en el componente de sanitización. No añadir un WebView ni payload de CVE en esta fase.

**Control:** comparación con el experimento fernandoconislla/SIMA-store-exp. **Estado:** dependencia declarada; resolución/visibilidad APK no comprobada.

## M3 — Insecure Authentication/Authorization

**Función.** Un PIN de cuatro dígitos protege la visualización normal de claves compradas. En primer inicio de sesión por usuario se registra y confirma el PIN en PinActivity, con un solo campo real EditText y cuatro casillas visuales. Modo posterior VERIFY.

**Defecto:** intentos ilimitados, sin retardo creciente, rate limit ni bloqueo. El PIN es local, no viaja a FastAPI; se guarda por user_id como hash SHA-256 sin salt en SQLite sima_local.db, tabla pin_security(user_id,pin_hash,updated_at).

**Ataque.** Automatizar 0000–9999 mediante ADB, simulando interacción real con el campo y el botón. No parchear verifyPin() ni extraer el hash de M4. **Resultado:** PIN correcto aceptado y habilitación del flujo habitual de visualización.

**Pruebas de aceptación:** ceros iniciales, exactamente cuatro dígitos, rechazo de PIN erróneo sin bloqueo, repetición de intentos, cambio Alice/Bob, cierre y reinicio, ausencia del PIN en tráfico API. **Estado:** código presente, automatización real pendiente.

## M4 — Insufficient Input/Output Validation

**Funcionalidad legítima:** en «Mi biblioteca» el usuario busca títulos adquiridos tanto online como offline. `GET /api/library` sincroniza al abrir la biblioteca cuando el backend está disponible; un índice SQLite `library_index` contiene solo metadatos por usuario. No duplica las claves: las licencias permanecen en el JSON AES-GCM de M10. La tienda y su búsqueda comercial continúan online.

**Defecto implementado en fuente:** la consulta `LibraryIndexStore.search()` concatena sin parametrizar el texto introducido en «Search purchased games» en `SELECT game_id,title,platform,image,order_id,purchased_at FROM library_index WHERE user_id=... AND title LIKE '%...%' ORDER BY title COLLATE NOCASE`. Usa `rawQuery` local, no SQLi de FastAPI.

**Objetivo:** mediante `UNION SELECT` mostrar `pin_security.pin_hash` (SHA-256) como título de un resultado sintético, **sin conocer el PIN**. El resultado sintético carece de «Ver clave», y no permite acceder a una licencia. La preparación consiste en registrar normalmente un PIN de cuatro dígitos, sincronizar una vez la biblioteca de una cuenta demo y buscar desde Android. Ejemplo con Alice (101):

```sql
' UNION SELECT -1,pin_hash,'PIN hash','',0,'' FROM pin_security WHERE user_id = 101 -- 
```

**Controles:** búsqueda normal devuelve solo juegos comprados; texto inexistente no encuentra coincidencias; SQL inválido muestra error sin cerrar app; el hash se compara con el registro local; M3 sigue verificando el PIN sin cambios; M8.2 y M10 siguen leyendo la misma caché cifrada; cerrar la conexión no impide consultar un índice sincronizado.

**Estado:** implementado en Android en commit a7eeff99; se añadió prueba instrumentada `LibrarySearchInjectionTest`, pero la ejecución en Genymotion/ADB y la compilación Gradle requieren verificación. [Especificación de explotación M4](M4_SQLITE_LOCAL_LIBRARY_SEARCH.md).

## M5 — Insecure Communication

**Comportamiento correcto previo.** Conexiones HTTPS deben validar cadena de confianza y nombre de host mediante TLS estándar. El defecto de laboratorio es ausencia de certificate pinning, NO un TrustManager o HostnameVerifier que acepte cualquier certificado.

**Preparación Android.** network_security_config.xml incluye debug-overrides con CA instalada por el usuario para builds de prueba; no hay pins configurados. La app admite una URL HTTPS; el backend habitual usa HTTP en puerto 8100 y ello **no demuestra** missing pinning.

**Prueba requerida.** Exponer servicio mediante proxy/terminador TLS, confiar explícitamente en una CA de Burp en dispositivo de laboratorio, interceptar HTTPS en app sin pinning y contrastar con build de control que sí fije certificado/clave pública. Sin CA confiable, fallar la conexión TLS es comportamiento normal. **Estado: parcial, falta despliegue HTTPS y evidencia MITM.**

## M6 — Inadequate Privacy Controls

**Mecanismo de fuente actualizado:** después del login correcto, `GET /api/me` devuelve un perfil ficticio de siete campos (`id`, `name`, `email`, `phone`, `billing_address`, `date_of_birth`, `last_login_ip`). `JsonParsers.parseUser` y `User` conservan compatibilidad con los tres nombres históricos y recogen las cuatro nuevas propiedades. `SessionStore` conserva los tres campos históricos; los cuatro campos adicionales se muestran desde el objeto recibido en vivo por Mi perfil, sin ampliar la persistencia PII en SharedPreferences.

**Defecto deliberado:** `M6PrivacyLogger`, invocado solo tras `GET /api/me` exitoso en `LoginActivity`, registra los siete campos mediante `Log.d("SIMA_LOGIN", ...)` sin contraseña, JWT, PIN ni claves de activación.

**Prueba:** iniciar sesión en emulador demo y ejecutar `adb logcat -d -s SIMA_LOGIN:D`. Comparar cada valor literalmente con `GET /api/me`; verificar que no existe registro tras login fallido. El acceso a logs requiere condiciones de depuración/ADB; no extrapolar a todas las apps Android. M7 sigue siendo un control separado de root en Mi perfil.

**Estado:** siete campos implementados en fuente; **validación dinámica pendiente**. La prueba aportada anteriormente del 4-dic-2026 cubrió solo tres propiedades. Ver [WALKTHROUGH.md](../WALKTHROUGH.md) para procedimiento detallado y formato esperado.

## M7 — Insufficient Binary Protections

**Implemented in Android source:** RootBeer 0.1.2 public detection methods for known root app packages, binaries su/Magisk/BusyBox, PATH su, unsafe properties, RW system paths, test keys and native su; complementary explicit ADB-root signal when `service.adb.root=1` on userdebug/eng/debuggable build. `ro.debuggable=1` alone does not prove root. Individual diagnostic outcomes use `SIMA_M7`.

**Intentional weakness:** all root evaluation returns through the single `public static boolean RootDetector.isRooted(Context)` call; `ProfileActivity` is the only consumer, running it off the UI thread. A single Frida hook returning `false` bypasses all probes. Authentication, API, PIN and other challenges remain unaffected.

**Validation:** tests were added, not executed in an Android emulator; root/unrooted/Frida device reproduction and build are pending. See [M7 walkthrough](../WALKTHROUGH.md).

## M8.1 — Security Misconfiguration: debuggable

**Defecto:** variante release-like configurada intencionalmente con release.isDebuggable = true en android/app/build.gradle.kts. Un APK debug convencional siempre puede ser depurable y no prueba este caso.

**Prueba.** Compilar una variante release-like, examinar manifiesto final/propiedad debuggable y adjuntar depurador usando dispositivo autorizado. Control: release correcto no depurable. **Estado:** Gradle configurado; APK final no inspeccionado.

## M8.2 — Security Misconfiguration: exported Protected Library

**Updated flow:** selecting Library from MainActivity triggers login if needed, then PinActivity SETUP/VERIFY and a fullscreen ProtectedLibraryActivity. The existing LibraryFragment is hosted there and no per-game PIN is required. Cancel/back does not select Library tab. MainActivity keeps the last tab selected.

**Deliberate issue:** AndroidManifest.xml exports `com.simastore.ui.ProtectedLibraryActivity` while `ActivationKeyActivity` is internal (`exported=false`), eliminating the older direct-key external entry; it checks `SessionStore` only, **not PIN or authorization issued by PinActivity**. From an authenticated session, `adb shell am start -n com.simastore/.ui.ProtectedLibraryActivity` opens the entire owned library without parameters or Frida. License keys are still resolved only from the current account's AES-GCM vault. No other accounts are accessible without their valid session.

**M3:** four-digit SHA-256 local PIN and unlimited attempts remain; success is now Protected Library, not a game key screen; historical exploit evidence for old APK does not validate the new destination. **M1/M4/M6/M7/M8.1/M9/M10** unchanged. **Status:** implemented in source, not verified on emulator. See [WALKTHROUGH](../WALKTHROUGH.md).

## M9 — Insecure Data Storage

**Defecto.** Token JWT guardado como texto sin cifrar en las SharedPreferences privadas sima_session (clave jwt_token), MODE_PRIVATE, por SessionStore. El almacenamiento privado no permite lectura por cualquier app normal; se presupone un entorno de prueba con acceso ADB/root adecuado.

**Prueba.** Iniciar sesión legítimamente, obtener el fichero de preferencias con acceso autorizado, extraer token vigente y reutilizarlo en GET /api/orders mediante Authorization: Bearer TOKEN; control sin token o inválido. No recuperar PIN, clave M1 o clave AES. **Estado:** persistencia implementada; exfiltración y reutilización pendientes.

## M10 — Insufficient Cryptography

**Función.** Tras login, compra o respuesta exitosa de biblioteca, la app sincroniza claves ficticias de GET /api/library a un fichero cifrado por usuario: /data/user/0/com.simastore/files/licenses_<user_id>.json. Permanecen al cerrar sesión; un usuario no consulta mediante la app las claves de otro.

**Criptografía implementada.** AES-256-GCM con nonce aleatorio de 12 bytes por operación, etiqueta GCM incluida en ciphertext y AAD basado en user_id. Sobre JSON con version, user_id, algorithm, iv y ciphertext; el texto descifrado contiene títulos y license_key. La frase fija SIMA-Store-Secret-Key está dentro del APK y se transforma mediante SHA-256 a una clave AES de 32 bytes; SHA-256 no oculta ni fortalece sustancialmente un secreto público hardcodeado.

**Defecto:** administración de clave insegura, no debilidad de AES-GCM. **Prueba:** ingeniería inversa para obtener frase, extracción local autorizada del JSON, descifrado offline con android/labs/m10/decrypt_licenses.py y verificación de al menos una licencia demo. Controles: clave falsa o ciphertext modificado debe fallar por autenticación GCM. Sin explotar M3, M4 o M8.2. **Estado:** fuente Android y script presentes; descifrado en dispositivo real pendiente.

## Auditoría de independencia y criterios de aceptación

- M1 y M10: credencial de integración versus clave criptográfica de almacenamiento; valores y objetivos distintos.
- M3 y M4: obtener PIN por interfaz versus extraer hash por SQLi, sin requisito de cadena.
- M3 y M8.2: adivinar PIN versus saltarse únicamente el control local de navegación de PIN por Intent.
- M8.2 y M10: la Activity muestra licencia usando código normal versus el atacante descifra fichero offline.
- M6 y M9: datos personales de Logcat versus token en fichero SharedPreferences.
- M7 y M8.1: veredicto local del root checker versus atributo depurable de una variante compilada.
- M5 y M10: seguridad de TLS versus secreto persistente del almacenamiento.
- Cada laboratorio tendrá precondiciones, preparación independiente, petición/acción legítima, entrada del atacante, evidencia positiva, control negativo, restablecimiento y resultado de emulador/compilación. No confundir código escrito con reto validado.
- Cambios en endpoints: actualizar FastAPI, Swagger unificado, snapshot OpenAPI, tests y README en el mismo commit. Ninguna de estas definiciones agrega endpoints nuevos.

## Archivos y fuentes de verdad

- docs/OWASP_MOBILE_LAB_SPEC.md (matriz y antecedentes)
- android/docs/IMPLEMENTATION_REPORT.md (detalle implementación de fuente)
- android/docs/M1_LICENSE_VALIDATOR_ANDROID.md
- docs/LICENSE_VALIDATOR.md (contrato FastAPI)
- android/app/src/main/AndroidManifest.xml
- android/app/build.gradle.kts
- docs/openapi.json (contrato backend)
- android/labs/m10/decrypt_licenses.py
- https://github.com/fernandoconislla/SIMA-store-exp (solo experimento M2)
