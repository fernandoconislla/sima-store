# SIMA Store — Especificación de implementación Android para Gemini

**Versión:** 1.0 — 2026-12-03  
**Propósito:** documento operativo para implementar el cliente en Android Studio mediante Gemini.  
**Estado:** especificación, **no** afirmación de que el APK o las vulnerabilidades estén implementados.  
**Proyecto principal:** `fernandoconislla/sima-store`. **No confundir** con `SIMA-store-exp`, experimento aislado de M2.

## 0. Instrucción principal para Gemini

Implementa **por etapas** una aplicación de venta de claves digitales ficticias de videojuegos llamada SIMA Store. **Android nativo Java + XML**, NO Kotlin, Jetpack Compose, WebView para interfaz principal, Flutter ni React Native. Reutiliza todo lo existente del repositorio: API FastAPI, Swagger, datos de demostración, identidad SVG y tokens de marca. **Primero implementa y prueba el recorrido comercial legítimo**; añade los escenarios deliberadamente inseguros solamente en la fase de laboratorio y sin inventar funcionalidades comerciales. Cada cambio debe compilar, ser verificable y no romper las otras pruebas.

**No sustituyas ni reescribas el backend actual automáticamente.** Existe un backend FastAPI + SQLite con ocho endpoints reales. La opción de reducirlo en el futuro a un servicio mínimo es una **dirección de arquitectura a estudiar**, no una migración autorizada. Preserva el contrato actual hasta una decisión expresa.

## 1. Fuente de verdad y precedencia

1. `docs/openapi.json` y la API FastAPI existente: contrato de red **actual**, no inventar campos.
2. `docs/BRAND_GUIDE.md`, `public/brand/*`, `design/android/res/values/colors.xml`: identidad visual **aprobada**.
3. `docs/DEMO_DATA.md`: datos existentes y credenciales ficticias.
4. Este documento: comportamiento del cliente y requisitos de desarrollo.
5. `docs/OWASP_MOBILE_LAB_SPEC.md`: escenarios, delimitaciones, criterios de prueba y pendientes.
6. `SIMA-store-exp`: referencia técnica de M2, **no** el cliente principal.

Ante discrepancias, informa el conflicto y preserva los contratos que ya funcionan; no sustituyas silenciosamente nombres, rutas, IDs o endpoints.

## 2. Identidad visual y UX

- Marca: **SIMA Store**, tienda **móvil** de claves digitales de videojuegos ficticios. **Idioma obligatorio del cliente: inglés (en-US), moneda USD ($), incluyendo login, registro, navegación, catálogo, precios, carrito, pedidos, biblioteca, perfil y avisos.** No ejecuta ni instala juegos.
- Referente de jerarquía visual: PlayStation App; **no copiar logotipos ni activos**.
- Paleta de marca **exactamente cuatro colores**: `#10131B` (fondo negro azulado), `#2672E8` (CTA azul), `#FFFFFF` (texto), `#886AFF` (acento violeta). Tonos derivados y colores semánticos de error permitidos según `docs/BRAND_GUIDE.md`.
- Isotipo oficial de **mando de videojuegos monocromático V2**. Fuente maestra `public/brand/controller-v2.svg`; VectorDrawable `design/android/res/drawable/ic_sima_controller.xml`; el símbolo solo utiliza `#2672E8` y tiene controles transparentes. No redibujar el mando V1 ni agregar varios colores a la figura.
- Interfaz vertical, responsive para móviles Android, Roboto/sistema, blancos sobre fondos oscuros, controles táctiles >=48dp, etiquetas legibles, estados loading/error/empty/success.
- Navegación principal: **Store / Biblioteca / Pedidos / Cuenta**; carrito accesible desde cabecera.
- Evitar filtros por género, ordenamiento, banners superfluos, suscripciones o funcionalidades inexistentes en API.
- **Juegos iniciales para el cliente Android:** Grand Theft Auto VI (1001), Call of Duty: Modern Warfare 4 (1002), Resident Evil Requiem (1003), Marvel's Wolverine (1004), EA SPORTS FC 27 (1005). Todos en inglés, edición ficticia PS5, con imágenes originales de demostración desde `/images/`. No insinuar claves genuinas ni afiliación editorial.
- Referencias: `public/brand/home-android.svg`, `public/brand/board.svg`, `public/brand/icon.svg`.

## 3. Stack y estructura Android

- Lenguaje: Java 17 compatible con Android; vistas XML tradicionales (Activity/Fragment según conveniencia).
- Módulo principal `android-app/` para **no alterar** el código FastAPI ni confundirlo con `android/` de documentación. Si Android Studio requiere abrir un subproyecto, debe abrirse `android-app/`.
- Package/applicationId propuesto `com.sima.store` (establecer antes de implementar y mantenerlo consistente; no reutilizar `com.sima.experiment`).
- Gradle Android; fijar versiones estables compatibles con Android Studio instalado y documentar versiones, minSdk y targetSdk. Como base del experimento M2: Java 17, compileSdk 35, minSdk 26; adaptar target a requisitos actuales del toolchain si se justifica y anotar el cambio.
- HTTP: un cliente Java encapsulado en `ApiClient`/`ApiService` y modelos tipados; nunca hacer solicitudes en hilo principal. Controlar timeout, cancelación, códigos 400/401/404/409 y caída de servidor.
- Almacenamiento: SQLite local exclusivamente para estado/funciones acordadas (PIN y, si se justifica, caché controlada); SharedPreferences para sesión del laboratorio M9; archivo JSON cifrado para la copia local de claves M10.
- Persistir carrito de forma local; **los precios y la titularidad de la compra los determina el backend**, no el cliente.
- No registrar JWT/contraseñas en Logcat; M6 registra solo PII ficticia seleccionada por diseño.
- No activar globalmente root blocking: M7 solo se ejecuta al abrir **Mi perfil**.
- App usada solo en laboratorio local/autorizado. Ningún dato bancario o clave de videojuego real.

Estructura sugerida:
```text
android-app/
  app/src/main/
    java/com/sima/store/
      ui/              (Login, Register, Main, Store, Detail, Cart, Orders,
                        Library, Account, Profile, Pin, ActivationKey)
      data/api/        (ApiClient, DTOs, mappers)
      data/local/      (PinDatabaseHelper, PinRepository, CartStore,
                        SessionStore, EncryptedLicenseStore)
      security/        (PinVerifier, RootDetector, CryptoService)
    res/layout/        (activity_*.xml, fragment_*.xml, item_*.xml)
    res/values/        (colors.xml, strings.xml, themes.xml)
    AndroidManifest.xml
  build.gradle
```
No imponer arquitectura ceremonial; preferir código pequeño, modular y testeable.

## 4. Recorrido funcional obligatorio

1. Iniciar app → Store catálogo accesible; navegar al detalle de 5 videojuegos y sus portadas originales.
2. Registrar usuario e iniciar sesión mediante API existente. Cargar usuario con `GET /api/me` porque el endpoint de login **actual solo devuelve token**, no objeto `user`; registrar PII de M6 solo tras cargar el perfil. El backend ya devuelve siete propiedades ficticias de identidad; su exposición en Logcat requiere una implementación Android posterior y pruebas independientes.
3. Si el usuario no tiene PIN local asociado a su identidad, abrir `PinActivity` modo `SETUP`: introducir, confirmar y persistir PIN 4 dígitos (ver sección 6). Si ya lo tiene, no exigir configuración adicional.
4. Store → juego → añadir al carrito local → `POST /api/orders` con IDs → confirmar resultado. Mostrar errores de duplicados/precios/servidor.
5. Pedidos: `GET /api/orders`; Biblioteca: `GET /api/library`, ambas con Bearer JWT.
6. Biblioteca muestra juegos comprados sin exponer inmediatamente sus claves. Botón **Ver clave** → `PinActivity` modo `VERIFY` → en flujo legítimo `ActivationKeyActivity` muestra clave.
7. Cuenta → Mi perfil: carga `GET /api/me`; reservar gancho para M7 root detection únicamente al abrir el perfil. Cerrar sesión elimina sesión persistida y estado de desbloqueo transitorio; definir qué se conserva del PIN por usuario en el mismo dispositivo.
8. Reabrir app: conservar JWT hasta expiración; ante 401 solicitar nuevo login. No usar PIN como sustituto de autenticación del backend.

**Nota de contrato clave:** el backend hoy devuelve `license_key` en `GET /api/library`. El PIN es por diseño **barrera local de visualización**, no autorización criptográfica ni del servidor. Para M10 se creará una copia cifrada local; el flujo de obtención y caché de claves debe explicarse claramente y no depender de explotar otro reto.

## 5. API vigente — no inventar rutas

Base de desarrollo existente: `http://<IP_DE_KALI>:8100` accesible desde Genymotion. `localhost` en Android no es Kali. En producción de la prueba M5 debe habilitarse **HTTPS** con certificado/conexión reproducible; la API actual documentada usa HTTP y **no** prueba Certificate Pinning.

| Método | Endpoint | Autenticación | Uso |
|---|---|---|---|
| POST | `/api/auth/register` | No | Registrar |
| POST | `/api/auth/login` | No | Emitir JWT |
| GET | `/api/me` | Bearer JWT | Perfil |
| GET | `/api/games?q=` | JWT opcional; si se envía, debe ser válido | Catálogo y búsqueda **remota actual** |
| GET | `/api/games/{id}` | JWT opcional; si se envía, debe ser válido | Detalle |
| POST | `/api/orders` | Bearer JWT | Compra simulada; cuerpo `{"game_ids":[1001]}` |
| GET | `/api/orders` | Bearer JWT | Pedidos |
| GET | `/api/library` | Bearer JWT | Juegos y licencias |

**Cliente Android:** enviar el encabezado `Authorization: Bearer <JWT>` en **todas** las solicitudes API cuando exista sesión activa, incluidos `GET /api/games` y `GET /api/games/{id}`. Si no hay sesión, las dos consultas de catálogo siguen siendo públicas. Si se envía un JWT inválido o expirado, el backend responderá `401`, por lo que la app debe gestionar la sesión inválida en vez de ocultar el error.

Los precios son ficticios y se expresan con el símbolo `# SIMA Store — Especificación de implementación Android para Gemini

**Versión:** 1.0 — 2026-12-03  
**Propósito:** documento operativo para implementar el cliente en Android Studio mediante Gemini.  
**Estado:** especificación, **no** afirmación de que el APK o las vulnerabilidades estén implementados.  
**Proyecto principal:** `fernandoconislla/sima-store`. **No confundir** con `SIMA-store-exp`, experimento aislado de M2.

## 0. Instrucción principal para Gemini

Implementa **por etapas** una aplicación de venta de claves digitales ficticias de videojuegos llamada SIMA Store. **Android nativo Java + XML**, NO Kotlin, Jetpack Compose, WebView para interfaz principal, Flutter ni React Native. Reutiliza todo lo existente del repositorio: API FastAPI, Swagger, datos de demostración, identidad SVG y tokens de marca. **Primero implementa y prueba el recorrido comercial legítimo**; añade los escenarios deliberadamente inseguros solamente en la fase de laboratorio y sin inventar funcionalidades comerciales. Cada cambio debe compilar, ser verificable y no romper las otras pruebas.

**No sustituyas ni reescribas el backend actual automáticamente.** Existe un backend FastAPI + SQLite con ocho endpoints reales. La opción de reducirlo en el futuro a un servicio mínimo es una **dirección de arquitectura a estudiar**, no una migración autorizada. Preserva el contrato actual hasta una decisión expresa.

## 1. Fuente de verdad y precedencia

1. `docs/openapi.json` y la API FastAPI existente: contrato de red **actual**, no inventar campos.
2. `docs/BRAND_GUIDE.md`, `public/brand/*`, `design/android/res/values/colors.xml`: identidad visual **aprobada**.
3. `docs/DEMO_DATA.md`: datos existentes y credenciales ficticias.
4. Este documento: comportamiento del cliente y requisitos de desarrollo.
5. `docs/OWASP_MOBILE_LAB_SPEC.md`: escenarios, delimitaciones, criterios de prueba y pendientes.
6. `SIMA-store-exp`: referencia técnica de M2, **no** el cliente principal.

Ante discrepancias, informa el conflicto y preserva los contratos que ya funcionan; no sustituyas silenciosamente nombres, rutas, IDs o endpoints.

## 2. Identidad visual y UX

- Marca: **SIMA Store**, tienda **móvil** de claves digitales de videojuegos ficticios. **Idioma obligatorio del cliente: inglés (en-US), moneda USD ($), incluyendo login, registro, navegación, catálogo, precios, carrito, pedidos, biblioteca, perfil y avisos.** No ejecuta ni instala juegos.
- Referente de jerarquía visual: PlayStation App; **no copiar logotipos ni activos**.
- Paleta de marca **exactamente cuatro colores**: `#10131B` (fondo negro azulado), `#2672E8` (CTA azul), `#FFFFFF` (texto), `#886AFF` (acento violeta). Tonos derivados y colores semánticos de error permitidos según `docs/BRAND_GUIDE.md`.
- Isotipo oficial de **mando de videojuegos monocromático V2**. Fuente maestra `public/brand/controller-v2.svg`; VectorDrawable `design/android/res/drawable/ic_sima_controller.xml`; el símbolo solo utiliza `#2672E8` y tiene controles transparentes. No redibujar el mando V1 ni agregar varios colores a la figura.
- Interfaz vertical, responsive para móviles Android, Roboto/sistema, blancos sobre fondos oscuros, controles táctiles >=48dp, etiquetas legibles, estados loading/error/empty/success.
- Navegación principal: **Store / Biblioteca / Pedidos / Cuenta**; carrito accesible desde cabecera.
- Evitar filtros por género, ordenamiento, banners superfluos, suscripciones o funcionalidades inexistentes en API.
- **Juegos iniciales para el cliente Android:** Grand Theft Auto VI (1001), Call of Duty: Modern Warfare 4 (1002), Resident Evil Requiem (1003), Marvel's Wolverine (1004), EA SPORTS FC 27 (1005). Todos en inglés, edición ficticia PS5, con imágenes originales de demostración desde `/images/`. No insinuar claves genuinas ni afiliación editorial.
- Referencias: `public/brand/home-android.svg`, `public/brand/board.svg`, `public/brand/icon.svg`.

## 3. Stack y estructura Android

- Lenguaje: Java 17 compatible con Android; vistas XML tradicionales (Activity/Fragment según conveniencia).
- Módulo principal `android-app/` para **no alterar** el código FastAPI ni confundirlo con `android/` de documentación. Si Android Studio requiere abrir un subproyecto, debe abrirse `android-app/`.
- Package/applicationId propuesto `com.sima.store` (establecer antes de implementar y mantenerlo consistente; no reutilizar `com.sima.experiment`).
- Gradle Android; fijar versiones estables compatibles con Android Studio instalado y documentar versiones, minSdk y targetSdk. Como base del experimento M2: Java 17, compileSdk 35, minSdk 26; adaptar target a requisitos actuales del toolchain si se justifica y anotar el cambio.
- HTTP: un cliente Java encapsulado en `ApiClient`/`ApiService` y modelos tipados; nunca hacer solicitudes en hilo principal. Controlar timeout, cancelación, códigos 400/401/404/409 y caída de servidor.
- Almacenamiento: SQLite local exclusivamente para estado/funciones acordadas (PIN y, si se justifica, caché controlada); SharedPreferences para sesión del laboratorio M9; archivo JSON cifrado para la copia local de claves M10.
- Persistir carrito de forma local; **los precios y la titularidad de la compra los determina el backend**, no el cliente.
- No registrar JWT/contraseñas en Logcat; M6 registra solo PII ficticia seleccionada por diseño.
- No activar globalmente root blocking: M7 solo se ejecuta al abrir **Mi perfil**.
- App usada solo en laboratorio local/autorizado. Ningún dato bancario o clave de videojuego real.

Estructura sugerida:
```text
android-app/
  app/src/main/
    java/com/sima/store/
      ui/              (Login, Register, Main, Store, Detail, Cart, Orders,
                        Library, Account, Profile, Pin, ActivationKey)
      data/api/        (ApiClient, DTOs, mappers)
      data/local/      (PinDatabaseHelper, PinRepository, CartStore,
                        SessionStore, EncryptedLicenseStore)
      security/        (PinVerifier, RootDetector, CryptoService)
    res/layout/        (activity_*.xml, fragment_*.xml, item_*.xml)
    res/values/        (colors.xml, strings.xml, themes.xml)
    AndroidManifest.xml
  build.gradle
```
No imponer arquitectura ceremonial; preferir código pequeño, modular y testeable.

## 4. Recorrido funcional obligatorio

1. Iniciar app → Store catálogo accesible; navegar al detalle de 5 videojuegos y sus portadas originales.
2. Registrar usuario e iniciar sesión mediante API existente. Cargar usuario con `GET /api/me` porque el endpoint de login **actual solo devuelve token**, no objeto `user`; registrar PII de M6 solo tras cargar el perfil. El backend ya devuelve siete propiedades ficticias de identidad; su exposición en Logcat requiere una implementación Android posterior y pruebas independientes.
3. Si el usuario no tiene PIN local asociado a su identidad, abrir `PinActivity` modo `SETUP`: introducir, confirmar y persistir PIN 4 dígitos (ver sección 6). Si ya lo tiene, no exigir configuración adicional.
4. Store → juego → añadir al carrito local → `POST /api/orders` con IDs → confirmar resultado. Mostrar errores de duplicados/precios/servidor.
5. Pedidos: `GET /api/orders`; Biblioteca: `GET /api/library`, ambas con Bearer JWT.
6. Biblioteca muestra juegos comprados sin exponer inmediatamente sus claves. Botón **Ver clave** → `PinActivity` modo `VERIFY` → en flujo legítimo `ActivationKeyActivity` muestra clave.
7. Cuenta → Mi perfil: carga `GET /api/me`; reservar gancho para M7 root detection únicamente al abrir el perfil. Cerrar sesión elimina sesión persistida y estado de desbloqueo transitorio; definir qué se conserva del PIN por usuario en el mismo dispositivo.
8. Reabrir app: conservar JWT hasta expiración; ante 401 solicitar nuevo login. No usar PIN como sustituto de autenticación del backend.

**Nota de contrato clave:** el backend hoy devuelve `license_key` en `GET /api/library`. El PIN es por diseño **barrera local de visualización**, no autorización criptográfica ni del servidor. Para M10 se creará una copia cifrada local; el flujo de obtención y caché de claves debe explicarse claramente y no depender de explotar otro reto.

## 5. API vigente — no inventar rutas

Base de desarrollo existente: `http://<IP_DE_KALI>:8100` accesible desde Genymotion. `localhost` en Android no es Kali. En producción de la prueba M5 debe habilitarse **HTTPS** con certificado/conexión reproducible; la API actual documentada usa HTTP y **no** prueba Certificate Pinning.

| Método | Endpoint | Autenticación | Uso |
|---|---|---|---|
| POST | `/api/auth/register` | No | Registrar |
| POST | `/api/auth/login` | No | Emitir JWT |
| GET | `/api/me` | Bearer JWT | Perfil |
| GET | `/api/games?q=` | JWT opcional; si se envía, debe ser válido | Catálogo y búsqueda **remota actual** |
| GET | `/api/games/{id}` | JWT opcional; si se envía, debe ser válido | Detalle |
| POST | `/api/orders` | Bearer JWT | Compra simulada; cuerpo `{"game_ids":[1001]}` |
| GET | `/api/orders` | Bearer JWT | Pedidos |
| GET | `/api/library` | Bearer JWT | Juegos y licencias |

**Cliente Android:** enviar el encabezado `Authorization: Bearer <JWT>` en **todas** las solicitudes API cuando exista sesión activa, incluidos `GET /api/games` y `GET /api/games/{id}`. Si no hay sesión, las dos consultas de catálogo siguen siendo públicas. Si se envía un JWT inválido o expirado, el backend responderá `401`, por lo que la app debe gestionar la sesión inválida en vez de ocultar el error.

 y formato `en-US`; no usar `S/` ni `PEN`. No traducir los nombres ni las rutas de los endpoints, JSON o códigos de error. Los textos visibles de la interfaz móvil estarán en inglés.

Swagger: `/api/docs`; OpenAPI: `/api/openapi.json`; snapshot: `docs/openapi.json`.
La búsqueda actual es remota, **no** SQLite. M4 exige una entrada local nueva, pendiente de diseño. No inventar SQLi en la búsqueda sin justificar primero una consulta local legítima.

Si una vulnerabilidad necesita un nuevo endpoint (ejemplo: M1), cambiar juntos `backend/main.py`, `backend/models.py`, tests, snapshot OpenAPI, documentación y UI. Comprobar `python -m pytest -q` y `python -m backend.export_openapi --check`.

## 6. PIN: contrato funcional compartido por M3, M4 y M8

- Una sola `PinActivity`, **NO exportada** (`android:exported="false"`).
- Modos `SETUP` (primer login; crear y confirmar) y `VERIFY` (antes de abrir una clave).
- Un único `EditText` Android real con `inputType="numberPassword"`, `digits="0123456789"`, `maxLength="4"`. Cuatro casillas visuales son indicadores, NO cuatro EditText independientes.
- Validar exactamente `[0-9]{4}`; preservar ceros iniciales.
- Validación del PIN completamente local; **nunca** enviarlo al backend.
- Guardar solo un **hash simple del PIN** en SQLite asociado al `user_id` (escenario deliberadamente inseguro); precisar algoritmo, nombre de tabla/campo y política de cambio en la implementación. Propuesta: SHA-256 hexadecimal sin salt para reproducibilidad educativa, pero **no confundir** con un almacenamiento adecuado en producción.
- M3: verificador sin límites ni backoff; pruebas ADB automatizan UI sin alterar función. Debe funcionar independientemente de M4.
- M4: extraer **solo el hash** mediante SQL Injection local; el reto **termina al obtener el hash**, sin fuerza bruta offline. **PENDIENTE:** diseñar un campo/flujo legítimo con SQLite local que permita `UNION SELECT` y mostrar el hash sin fabricar una caché comercial irracional. No implementar un vector elegido unilateralmente.
- M8.2: `ActivationKeyActivity` exportada, abierta directamente desde Intent explícito con `game_id`, sin estado de éxito de PIN en la Activity; bypass independiente de M3/M4. La clave tiene que ser resoluble mediante datos legítimos **ya preparados** de la sesión demo, sin exigir explotación previa de M10.
- Es un **control local de UI**, no sustituye autorización del backend. Documentar esta limitación honestamente.
- M3/M4/M8 pueden usar el mismo PIN/dato, pero **sus pruebas no pueden depender unas de otras**.

## 7. Seguridad y separación de laboratorios

La matriz completa y auditoría están en `docs/OWASP_MOBILE_LAB_SPEC.md`. Una vulnerabilidad no habilitará ni bloqueará otra. Preparar estados reproducibles por usuario/perfil de prueba, scripts de restablecimiento únicamente de datos de demo y evidencias independientes.

### No implementar por adelantado sin diseño confirmado

- M4 no tiene vector de entrada local aprobado.
- M1 cuenta con el **backend de validación de licencias ficticias** en `/license-validator/api/licenses/validate` y Swagger unificado `/api/docs` (categoría **License Validator**). Requiere `X-API-Key: SIMA_LICENSE_VALIDATOR_KEY` en entorno de laboratorio; aún no se ha integrado ni verificado en una APK. No confundir esta credencial de servicio con el JWT ni con la clave AES.
- M5 `Missing Certificate Pinning` no es automáticamente TLS inseguro; el experimento requiere un HTTPS confiable para Android + intermediario con CA explícitamente confiada para probar el pinning. **No** introducir `TrustManager` que acepte todo y llamarlo pinning.
- M2 inicialmente solo incorpora **jsoup 1.14.3**; no añadir todavía el exploit CVE/WebView. El experimento comparativo está separado.
- M8 son **dos** casos, aunque el MVP inicial tenga una categoría M8.

## 8. Orden de trabajo solicitado a Gemini

**Fase A — Auditoría:** leer archivos actuales, identificar módulos faltantes, presentar lista de cambios sin reescribir API.  
**Fase B — Cliente funcional:** proyecto Android Studio Java/XML, tema, icono, catálogo, autenticación, carrito, pedidos, biblioteca, perfil y navegación. Construir APK debug e instalar en Genymotion.  
**Fase C — PIN y datos locales:** completar `PinActivity`, SQLite del PIN, almacenamiento de sesión, caché cifrada de licencias con datos ficticios; pruebas de creación/verificación/rotación de usuario.  
**Fase D — Vulnerabilidades:** integrar cada caso de la matriz de forma aislada; primero los definidos y con arquitectura comprobable, dejar M4 pendiente hasta cerrar entrada. M8.1 y M8.2 separados.  
**Fase E — Verificación:** pruebas de UI, pruebas de API, compilación Android, smoke tests con Genymotion/ADB, y prueba de independencia por escenario. Documentar los pasos manuales pendientes si el entorno carece de Android SDK/Genymotion.

## 9. Criterios de aceptación y reporte

- El APK inicia sin cierres inesperados y muestra cinco juegos con portadas.
- Alice y Bob pueden autenticar, comprar ficticiamente, ver solo biblioteca y pedidos propios.
- PIN: setup/confirmación 4 dígitos, verificación local, 4 indicadores visuales, teclado Android, no salida al backend.
- `PinActivity` no exportada; `ActivationKeyActivity` exportada **solo en versión vulnerable del laboratorio**.
- M7 solo bloquea perfil en dispositivo rooteado; Store, login, biblioteca y PIN siguen funcionando.
- La API actual continúa satisfaciendo sus pruebas originales; Swagger coincide con código real.
- Entregar **por fase**: archivos modificados, razón, comandos ejecutados, pruebas pasadas/fallidas, evidencia y pendientes; **no afirmar** que se compiló/probó si no se ejecutó.
- No subir secretos reales. Todas las claves, PINes, JWT y cuentas son ficticios y educativos.
