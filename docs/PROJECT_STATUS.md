# Estado de SIMA Store — consolidado al 4 de diciembre de 2026

## Aplicación funcional y arquitectura

- Backend: Python 3.13 + FastAPI, SQLite, JWT HS256 y Docker de un solo contenedor. Puerto 8100; compose con restart: "no".
- API comercial: ocho operaciones (registro, login, perfil, lista de juegos, detalle, órdenes nueva/listado y biblioteca). Validador de licencias: novena operación REST. Swagger unificado en http://localhost:8100/api/docs, snapshot docs/openapi.json.
- Credencial de integración del laboratorio M1: SIMA_LICENSE_VALIDATOR_KEY (separada de JWT y AES).
- Datos de muestra: Alice Johnson ID 101 y Bob Smith ID 102; tienda ficticia de claves digitales de videojuegos, precios USD. `GET /api/me` devuelve siete propiedades (id, name, email, phone, billing_address, date_of_birth, last_login_ip) autenticadas por JWT, con datos M6 totalmente ficticios.
- **Cliente Android completo publicado** en android/ el 4-dic-2026; Java + XML, paquete com.simastore, minSdk 26, compileSdk y targetSdk 37, proyecto Gradle con Java 17, recursos e interfaces.
- El Android contiene Store, detalle, carrito, login, registro, cuenta, perfil, biblioteca, pedidos, PIN y pantalla de clave/validación de licencia.
- Se incorporaron correcciones de ciclo de vida de Fragments para los cierres observados al lanzar LoginActivity o PinActivity. Se documentan en android/CRASH_FIX_NOTES.md. Su compilación y reproducción instrumentada aún no se han acreditado.

## Vulnerabilidades OWASP Mobile Top 10:2024

**Documento normativo detallado:** [Escenarios de laboratorio M1–M10](OWASP_MOBILE_SCENARIOS_2026-12-04.md). **Matriz de antecedentes:** [OWASP_MOBILE_LAB_SPEC.md](OWASP_MOBILE_LAB_SPEC.md).

Se han definido **11 casos**, pues M8 consta de dos pruebas. Estado de fuente (no confundir con explotación completada):

| Escenario | Estado |
|---|---|
| M1 credencial de validador hardcodeada | Android + FastAPI + Swagger implementados |
| M2 jsoup 1.14.3 | Dependencia Gradle declarada; exploit no implementado por decisión |
| M3 brute force PIN local | Existing PIN/ADB IDs retained; previous exploitation is historical and new Protected Library outcome awaits emulator re-test |
| M4 SQLi local extracción de hash PIN | **Implementado en fuente**: búsqueda local de biblioteca SQLite con UNION SELECT; prueba ADB/UI pendiente |
| M5 HTTPS sin certificate pinning | Configuración Android parcialmente preparada; TLS/Burp/comparación pendientes |
| M6 PII demo en Logcat | Backend: perfil JWT ampliado a siete campos con migración SQLite. Android: modelo, parser, pantalla Mi perfil y siete líneas Log.d SIMA_LOGIN implementados en fuente; nuevos campos PII no se persisten en preferencias; validación dinámica de siete campos pendiente (la evidencia histórica cubre tres). |
| M7 root detection bypass solo en perfil | RootBeer 0.1.2 + ADB-root signal + single hookable isRooted(Context) implemented; build and emulator/Frida checks pending |
| M8.1 release-like debuggable | Configurado; inspección APK pendiente |
| M8.2 Activity exportada sin comprobación de PIN | New full-screen exported ProtectedLibraryActivity checks session only; ADB bypass without parameters implemented; device validation pending |
| M9 JWT en SharedPreferences sin cifrar | Implementado en fuente; extracción/replay pendiente |
| M10 frase AES hardcodeada con JSON local AES-GCM | Implementado en fuente y script offline; prueba dispositivo pendiente |

**Sin validación afirmada:** no se ha comprobado compilación Android limpia en este entorno, ni las 11 demostraciones end-to-end en Genymotion. Presencia de código ≠ evidencia de explotación. Backend y documentación técnica deben validarse por sus propias pruebas CI.

## Protected Library — M3/M8.2 navigation

- MainActivity Library bottom-navigation item launches authentication (if needed) and then PinActivity. It is not selected as the active tab; cancellation keeps the previous page.
- PinActivity keeps 4-digit local storage/verification, unlimited attempts, `etPin`, and `btnPinSubmit`. MainActivity accepts the result only if the same user ID and JWT token are still active; success opens fullscreen ProtectedLibraryActivity. Another entry requires a new PIN.
- M8.2 deliberately exports ProtectedLibraryActivity. Its direct ADB entry checks existing session but does NOT check PIN evidence or any one-time grant; this is the intended lab flaw.
- ProtectedLibraryActivity hosts the original LibraryFragment for SQLite M4, synchronization and offline M10; its cards open ActivationKeyActivity without rechecking PIN, preserving M1 and encrypted licenses.
- ProtectedLibraryActivity is intentionally exported. ActivationKeyActivity is now internal (`android:exported=false`), preventing a second externally callable no-PIN route. All license details remain bound to the session user.
- Exiting or backgrounding Protected Library finishes its Activity. If an owned key detail is backgrounded, an Activity lifecycle callback also closes the underlying library, avoiding a retained unlocked view in Recents. Full Android build and emulator test of M3, M8.2 and user switching pending.

## Arquitectura de biblioteca híbrida y M4

- **Tienda**: online-first `GET /api/games` full snapshot → SQLite `games_catalog` (database v3); online search via `GET /api/games?q=`. Unreachable backend/timeout/no server/HTTP 5xx → local SQLite search, persistent **You're offline** notice and **Retry connection**. Offline game details can be browsed; no offline checkout.
- **Biblioteca**: sincronización de juegos comprados desde GET /api/library. Un índice SQLite `library_index` contiene solo metadatos (sin license_key), indexado por usuario.
- **Offline**: la biblioteca utiliza los registros previamente sincronizados y muestra aviso persistente; sin copia previa no inventa licencias ni compras.
- **M10 intacto**: las claves de activación siguen en el JSON cifrado AES-GCM por usuario. `ActivationKeyActivity` continúa leyéndolas desde este archivo.
- **M4**: now independently reachable in offline **Store → Search games**, `CatalogCacheStore.search()` intentionally concatenates SQL; `UNION SELECT` displays PIN hash as a game title. The original LibraryIndexStore search is retained, but no longer required to access the M4 exercise. See [walkthrough M4](../WALKTHROUGH.md).
- **Migración SQLite v1 → v2 → v3**: creates games_catalog alongside the existing library_index and pin_security tables without deleting PINs or licenses.
- **Estado de QA:** prueba instrumental añadida, pero compilación y explotación en emulador aún no ejecutadas.

## Android UI language — English-only audit

- The Android app is English-only; the default `res/values/strings.xml` now contains English copy across login, navigation, Store, cart, Library, orders, PIN, account, profile, backend configuration, offline messages and OWASP lab UI.
- Previously hardcoded Spanish API-client errors (server address absent, invalid JSON, unreachable server, license validation) are now in English.
- No `values-es` localization is added; app resources default to English regardless of device locale.
- **Store offline fallback:** both an unconfigured server and a configured but unreachable backend use the saved catalog and the English offline banner. Configuration remains accessible from the top bar; Library's encrypted offline storage remains independent.
- Backend-supplied error text can be shown as returned by `parseApiError`; changing that language would require separately auditing backend error contracts. Backend remains untouched.
- Static source check completed; full Android compilation and device-level regression of translations remain outstanding.

## Principios obligatorios

1. Todos los retos deben ser reproducibles con cuentas demo y sin explotar otro reto como requisito.
2. Mantener cada vulnerabilidad intencional sin «corregirla» por accidente durante cambios de interfaz o estabilidad.
3. El flujo comercial debe funcionar primero; las debilidades pertenecen a un entorno educativo y no a producción.
4. Cambios al backend: FastAPI + modelos + tests + Swagger/OpenAPI + README en un mismo commit.
5. Cambios Android solamente: no modificar contratos REST ni duplicar Swagger.
6. El experimento comparativo de M2 sigue separado: https://github.com/fernandoconislla/SIMA-store-exp.
7. Las decisiones posteriores y el código publicado prevalecen sobre valores obsoletos en guías históricas (por ejemplo, android-app/, com.sima.store, o «Android aún sin implementar»).

## Documentación relacionada

- [Especificación detallada actual](OWASP_MOBILE_SCENARIOS_2026-12-04.md)
- [Matriz histórica](OWASP_MOBILE_LAB_SPEC.md)
- [Informe de implementación Android](../android/docs/IMPLEMENTATION_REPORT.md)
- [Validador de licencias](LICENSE_VALIDATOR.md)
- [Estado del cliente Android recibido](../android/CURRENT_STATE.md) — histórico de auditoría del ZIP inicial

## M10 — archivo ciphertext-only

- El JSON final `licenses_<user_id>.json` contiene exclusivamente la propiedad `ciphertext`; el `.tmp` también es cifrado. El identificador del usuario y todas las licencias están dentro del texto cifrado.
- La clave AES-256-GCM procede de una frase recuperable del APK. El IV de 12 bytes ASCII `000000000000` permanece fijo y hardcodeado, lo que reproduce intencionalmente una debilidad de reutilización de nonce.
- El AAD sigue siendo el ID de usuario proporcionado por la sesión; el descifrado valida el identificador dentro del JSON cifrado. El nombre del archivo continúa revelando el ID.
- Compatibilidad con archivos antiguos que incluían `version`, `user_id`, `algorithm` e `iv`; las nuevas escrituras usan solo ciphertext. El script `android/labs/m10/decrypt_licenses.py` acepta el formato nuevo y el legado.
- Pruebas unitarias Python y Android instrumentadas actualizadas; ejecución en dispositivo pendiente.

## Compatibilidad Android con compras múltiples del backend

- El backend restringe nuevas compras a una licencia por usuario y juego (independientemente de la plataforma) y expone `purchased` en catálogo y detalle. `GET /api/library` sigue retornando cada clave emitida. El formato de `licenses_<user>.json` continúa siendo **únicamente** `{\"ciphertext\": \"...\"}` y guarda todas las licencias.
- El índice SQLite derivado `library_index` ahora tiene clave `(user_id, license_slot)` para no perder compras repetidas. Se reconstruye al migrar a v4 desde el archivo cifrado, sin modificar los hashes de PIN ni el catálogo offline M4.
- Protected Library pasa el `license_slot` local a ActivationKeyActivity (interna/no exportada), que resuelve una licencia específica y valida game_id y order_id. El bypass M8.2 de ProtectedLibraryActivity permanece sin extras ni PIN. Las búsquedas SQL deliberadamente vulnerables siguen presentes.
- Pruebas instrumentadas de claves repetidas agregadas; ejecución en dispositivo pendiente.

## Migración automática del archivo M10 heredado

- Al leer correctamente `licenses_<user_id>.json` en el formato anterior (`version`, `user_id`, `algorithm`, `iv`, `ciphertext`), Android reescribe de manera automática la copia local como `{ "ciphertext": "..." }`. La clave, el IV fijo y el identificador del usuario permanecen en el código y/o dentro del bloque cifrado, nunca como campos visibles del nuevo archivo.
- La reescritura utiliza el mismo procedimiento de archivo temporal con datos ya cifrados; si la migración falla se conserva la lectura de la copia antigua. Se añadió prueba instrumentada para el caso de migración y preservación de licencias.
