# SIMA Store — Proyecto principal (MVP V1.3)

> **Implementación con Gemini en Android Studio:** [Especificación técnica Android](docs/ANDROID_GEMINI_IMPLEMENTATION.md) · [Matriz OWASP y pruebas independientes](docs/OWASP_MOBILE_LAB_SPEC.md). Documentos de diseño; aún no implican APK implementado.
**Estado del repositorio:** backend funcional y guía de diseño; el cliente Android todavía no se ha implementado. Este proyecto es independiente de [SIMA-store-exp](https://github.com/fernandoconislla/SIMA-store-exp), que contiene el experimento M2.

### Navegación del repositorio

- [Estado y pendientes](docs/PROJECT_STATUS.md)
- [Guía de desarrollo, Docker y Swagger](docs/DEVELOPMENT.md)
- [Cliente Android: especificación y referencias](android/README.md)
- [Guía de identidad visual](docs/BRAND_GUIDE.md)
- [Datos de demostración](docs/DEMO_DATA.md)
- [OpenAPI 3.1.0](docs/openapi.json)
- [Independent license validator (M1)](docs/LICENSE_VALIDATOR.md)
- [Proyecto experimental M2](https://github.com/fernandoconislla/SIMA-store-exp)



Backend REST funcional para la aplicación **SIMA Store Android (Java + XML)**. **El contenido comercial (catálogo, mensajes de la API, Swagger y diseño móvil) está en inglés y la moneda es USD ($).** Es una tienda ficticia de **claves digitales de videojuegos**; no ejecuta ni instala juegos. Esta primera etapa mantiene el flujo comercial funcional; por decisión educativa, **la clave JWT está fija y es pública**. Las demás vulnerabilidades OWASP Mobile Top 10 se agregarán después.

## Identidad visual (Android)

La marca aprobada se encuentra dentro del proyecto, no en el experimento independiente M2.

- **Guía visual navegable:** `http://localhost:8100/brand/`
- **Lámina SVG:** `http://localhost:8100/brand/board.svg`
- **Mockup Android:** `http://localhost:8100/brand/home-android.svg`
- **Colores y reglas:** [docs/BRAND_GUIDE.md](docs/BRAND_GUIDE.md)
- **Tokens en JSON:** `public/brand/tokens.json`.
- **XML listo para Android:** `design/android/res/values/colors.xml`.

Paleta: **negro azulado `#10131B`** (base), **azul eléctrico `#2672E8`** (marca/CTA), **blanco `#FFFFFF`** (texto) y **violeta `#886AFF`** (acentos). Isotipo oficial **V2 monocromático** (mando azul sin violeta ni detalles añadidos): [SVG maestro](public/brand/controller-v2.svg), [icono Android](public/brand/icon.svg) y [guía de uso](docs/BRAND_GUIDE.md). La página de marca se sirve como contenido estático y **no añade endpoints comerciales ni cambia Swagger**.

## Stack y arquitectura

- **Python 3.13 + FastAPI**, Pydantic y Uvicorn.
- **SQLite** mediante `sqlite3` de la biblioteca estándar; sin servidor adicional.
- Autenticación mediante **JWT HS256**, expiración de 24 h y clave de laboratorio fija en `backend/main.py`. Hashes de contraseña **scrypt**.
- **Swagger UI autogenerado** desde los tipos Pydantic y las mismas rutas de FastAPI.
- **Un contenedor Docker**, base persistente en volumen; `restart: "no"`.
- Puerto `8100`. Veinte portadas pixel art individuales WebP (640 × 960), originales y no oficiales; los SVG anteriores se conservan como respaldo.

### Ejecutar en Kali Linux

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
sudo docker compose up -d --build
```

El contenedor se inicia en segundo plano. Para ver los logs:

```bash
sudo docker compose logs -f api
```

**Ctrl+C deja de seguir los logs sin apagar la API.** El contenedor incluye un `healthcheck` que consulta el catálogo por HTTP; verifica `healthy` con `sudo docker compose ps`. Para detener el servicio, utiliza `sudo docker compose stop`. Compose dispone de `stop_grace_period: 15s` para limitar la espera si el proceso no responde; no corrige bloqueos de Docker Engine o de la VM de Kali. Si detener tarda mucho más de cinco segundos, inspecciona `sudo journalctl -u docker -n 80 --no-pager` y `sudo journalctl -k -b -n 80 --no-pager`.

**Clave JWT fija, sin configuración:** el backend utiliza `SIMA_STORE_SECRET`, directamente en `backend/main.py`. No se necesita generar ni guardar secretos, ni crear `.env`. La clave es pública e intencionalmente insegura; **uso exclusivo del laboratorio**.

Para cambiar opcionalmente la carga de usuarios demo puedes utilizar `.env.example` como referencia de `SEED_DEMO_DATA`.

- **API:** `http://localhost:8100`
- **Swagger UI único (9 operaciones):** `http://localhost:8100/api/docs`
- **OpenAPI JSON:** `http://localhost:8100/api/openapi.json`
- **Detener sin borrar SQLite:** `sudo docker compose stop`. Para retirar contenedor y red preservando el volumen: `sudo docker compose down`
- **No reinicio automático:** `restart: "no"`.

> Si aún tienes el backend Node.js ejecutándose en el puerto `8100`, detén ese contenedor antes de levantar el backend Python. No es necesario arrancar dos backends.

**Genymotion:** Android debe utilizar como base de la API la IP de Kali accesible desde el emulador, por ejemplo `http://<IP_DE_KALI>:8100`; `localhost` dentro del emulador no apunta a Kali.

### Ejecución sin Docker (desarrollo)

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
export SQLITE_PATH="./data/sima.sqlite"
export SEED_DEMO_DATA=true
uvicorn backend.main:app --host 0.0.0.0 --port 8100
```

## API: 9 endpoints (8 comerciales + 1 validador)

| Método | Ruta | JWT | Función |
|---|---|---|---|
| `POST` | `/api/auth/register` | No | Crear cuenta de cliente |
| `POST` | `/api/auth/login` | No | Iniciar sesión y devolver JWT |
| `GET` | `/api/me` | Sí | Consultar perfil propio con 7 campos ficticios (M6) |
| `GET` | `/api/games` | Opcional; validar si se envía | Listar juegos; búsqueda opcional `?q=grand` |
| `GET` | `/api/games/{id}` | Opcional; validar si se envía | Consultar detalle |
| `POST` | `/api/orders` | Sí | Compra ficticia, con IDs de videojuegos |
| `GET` | `/api/orders` | Sí | Historial propio |
| `GET` | `/api/library` | Sí | Biblioteca propia y licencias ficticias |

**JWT en el catálogo:** `GET /api/games` y `GET /api/games/{id}` responden sin token (`200`), aceptan un token válido (`200`) y rechazan un token inválido o expirado (`401`). Cuando el usuario ya inició sesión, el futuro cliente Android debe enviar `Authorization: Bearer <JWT>` también en estas dos consultas. El cliente Android todavía no está implementado; esta regla queda documentada para su implementación.

Además de esas operaciones, FastAPI expone `/api/docs` y `/api/openapi.json`, y la app sirve archivos estáticos `/images/*.svg` y `/images/*.webp`.

La compra solo recibe identificadores, por ejemplo:

```http
POST /api/orders
Authorization: Bearer <JWT>
Content-Type: application/json

{"game_ids":[1001,1002]}
```

El backend obtiene los precios desde SQLite y realiza una transacción atómica. Si uno de los juegos es inexistente o ya fue comprado por ese usuario, no se realiza la compra. El carrito permanecerá localmente en Android.

**Compatibilidad del contrato anterior:** conservamos rutas, nombres JSON, respuestas y códigos principales de error (`400`, `401`, `404`, `409`). Los modelos no permiten propiedades inesperadas. No agregamos género, ordenamiento, paginación ni nuevas funciones comerciales.

## Datos iniciales

- **20 videojuegos digitales de demostración:** los cinco títulos existentes conservan IDs `1001`–`1005`, precios y portadas. Se agregan quince juegos (IDs `1006`–`1020`) con descripción en inglés, precio ficticio USD, portada individual (WebP pixel art o SVG), plataforma principal y ofertas con stock independiente.
- **Solo demostración:** las portadas son ilustraciones originales no oficiales inspiradas en cada videojuego. No existe afiliación con los editores y las claves entregadas no activan juegos reales.
## Credenciales del laboratorio

> **Solo para SIMA Store (entorno educativo).** Todas las credenciales de esta sección son deliberadamente públicas o corresponden a cuentas de prueba. No utilizar estos valores en servicios reales.

### Cuentas de demostración

| Usuario | ID de ejemplo | Correo | Contraseña |
|---|---|---|---|
| Alice Johnson | `101` | `alice@sima-store.test` | `SimaStoreDemo!` |
| Bob Smith | `102` | `bob@sima-store.test` | `SimaStoreDemo!` |

Las cuentas se crean automáticamente con `SEED_DEMO_DATA=true`. Los IDs son los esperados en una base nueva; en una base preexistente pueden ser diferentes. El PIN de cuatro dígitos **no tiene un valor predeterminado**: cada usuario lo configura en Android y no se envía al backend.

### Claves de laboratorio por funcionalidad

| Uso | Valor fijo de laboratorio | Dónde se utiliza |
|---|---|---|
| **M1 — API Key del validador** | `SIMA_LICENSE_VALIDATOR_KEY` | Header `X-API-Key` en `POST /license-validator/api/licenses/validate` |
| **JWT — secreto de firma del backend** | `SIMA_STORE_SECRET` | `backend/main.py`, firma/verificación de JWT HS256; **no es una contraseña de usuario** |
| **M10 — frase criptográfica prevista para Android** | `SIMA-Store-Secret-Key` | Clave derivada por SHA-256 para AES-256-GCM en el cliente de laboratorio; **no es la API Key M1** |

La frase M10 procede del diseño del cliente Android y se documenta como parámetro de integración; esta sección no certifica que el APK publicado en GitHub ya contenga dicho código. No hay un PIN común entre usuarios ni una contraseña de administrador adicional definida.

### Referencias para pruebas

- **Swagger unificado:** `http://localhost:8100/api/docs`
- **Servicio M1:** [documentación y solicitud de ejemplo](docs/LICENSE_VALIDATOR.md)
- **Usuarios y datos iniciales:** [datos demo](docs/DEMO_DATA.md)
- **Escenarios OWASP:** [especificación móvil](docs/OWASP_MOBILE_LAB_SPEC.md)


- **20 productos iniciales:** una portada pixel art WebP por juego y stock ficticio de diez licencias por plataforma ofrecida. La búsqueda por título funciona con `?q=`.
- **2 pedidos iniciales:** `5001` de Alice y `5003` de Bob, cada uno con un solo videojuego.
- **Bibliotecas iniciales:** un videojuego y una licencia ficticia por usuario.
- **One purchase per game:** a customer may buy a game only once across all offered platforms. Stock remains independent by platform.

Consulta [docs/DEMO_DATA.md](docs/DEMO_DATA.md) para importes y contenido de los pedidos.

Los precios de demostración mantienen sus valores numéricos y se expresan en USD; **no se realizó conversión cambiaria** porque el catálogo es ficticio. Los títulos de muestra anteriores se sustituyen automáticamente al arrancar con el volumen existente, conservando descripciones personalizadas y las compras creadas por usuarios. Para recrear los datos iniciales usa **Account → LAB SETTINGS → Reset Lab Data** en Android. No se importan compras de estados anteriores tras el reset.

La inicialización es **idempotente**: no duplica usuarios, pedidos ni claves existentes tras reiniciar. En instalaciones anteriores migra la contraseña predeterminada antigua de las cuentas demo al nuevo valor, sin sobrescribir contraseñas personalizadas. Por defecto `SEED_DEMO_DATA=true`. Para trabajar con una base **nueva** sin cuentas demo utiliza `SEED_DEMO_DATA=false` (los veinte juegos permanecen).

**Borrado de datos:** `sudo docker compose down -v` elimina el volumen SQLite y las compras existentes. **No cambia el secreto JWT hardcodeado**. Ejecutar únicamente si se desea reiniciar el laboratorio.

## Servicio de validación de licencias (M1)

SIMA Store incorpora un **validador de licencias ficticias separado del API comercial**, dentro del **mismo contenedor Docker**, puerto `8100` y base SQLite.

- **Swagger único:** `http://localhost:8100/api/docs` (incluye la categoría **License Validator**).
- **Endpoint:** `POST /license-validator/api/licenses/validate`
- **Header de servicio:** `X-API-Key: SIMA_LICENSE_VALIDATOR_KEY`
- **Body:** `{"game_id":1001,"license_key":"SIMA-00000065-00001389-000003E9"}`
- **Respuesta válida:** `{"valid":true,"game_id":1001,"game_title":"Grand Theft Auto VI"}`
- **Clave incorrecta o asociada a otro juego:** `{"valid":false,"game_id":null,"game_title":null}`.

La clave de servicio es **pública e insegura de manera intencional para el laboratorio M1**, y es independiente del JWT de las cuentas. La integración o extracción de la clave desde una APK Android todavía no está implementada ni probada. Consulta [docs/LICENSE_VALIDATOR.md](docs/LICENSE_VALIDATOR.md) para detalles y comandos de prueba. **Los nueve endpoints aparecen en el mismo Swagger**; las ocho rutas comerciales conservan su comportamiento. Los antiguos enlaces al Swagger/OpenAPI del validador redirigen al contrato unificado.

### Purchased status and single-license checkout

`GET /api/games` and `GET /api/games/{id}` include `purchased` (boolean). Authenticated accounts receive `true` for games they own on any platform. Guests receive `false`. Values come from SQLite via the account JWT, not from static lists.

`POST /api/orders` accepts the existing `{"game_ids":[1005]}` payload and the optional platform-aware syntax:

```json
{"items":[{"game_id":1005,"platform":"PS5","quantity":1}]}
```

Each account can acquire **one license per game, across all platforms**. Repeated IDs, duplicated lines or quantities greater than one are rejected (HTTP 400). A previously purchased game returns HTTP 409 `{"error":"GAME_ALREADY_PURCHASED","message":"You already own this game."}`. Stock is calculated by platform and checked transactionally; insufficient stock returns `409 INSUFFICIENT_LICENSE_STOCK`. A SQLite insert trigger also prevents concurrent or direct writes that would issue a new duplicate license. **Reset Lab Data** restores all twenty games and their platform offers, the two initial orders, one seeded license per account, and the original inventory.

### M6 — Datos personales ficticios de /api/me

`GET /api/me` devuelve exactamente **siete propiedades** del usuario identificado por su JWT: `id`, `name`, `email`, `phone`, `billing_address`, `date_of_birth`, `last_login_ip`. Los datos ampliados son ficticios y persisten en SQLite. Los campos `id`, `name`, `email` y las respuestas de registro continúan siendo compatibles; `POST /api/auth/register` mantiene sus tres propiedades de respuesta.

**Alice Johnson** (ID 101) tiene el teléfono `+1-202-555-0142`, dirección `100 Demo Street, Seattle`, fecha de nacimiento `1995-06-15` e IP de prueba `192.0.2.10`. **Bob Smith** (ID 102) tiene un perfil independiente. Las IP `192.0.2.x` son direcciones de documentación y **no** provienen de conexiones reales. Los perfiles recién registrados tienen `null` en los cuatro campos opcionales.

**Flujo de pruebas:** utiliza Reset Lab Data antes de empezar cada sesión. Restablece exactamente una compra ficticia por usuario (Alice: juego 1001, Bob: juego 1004) y las licencias de demostración. No necesitas migrar compras o claves anteriores. Los nombres anteriores `Alice`/`Bob` solo se expanden si no fueron personalizados; los cuatro campos nuevos se completan únicamente cuando son nulos.

**Alcance M6:** el backend permite que Android consuma los siete campos, pero esta modificación **no** cambia el código Android ni demuestra que las cuatro propiedades nuevas se impriman actualmente en Logcat.

### Swagger con datos de ejemplo de Alice

El contrato OpenAPI incluye **ejemplos reales del estado inicial de Alice (ID 101)** para `POST /api/auth/login`, `GET /api/me`, `GET /api/games`, `GET /api/games/{id}`, `GET /api/orders`, `GET /api/library` y `POST /license-validator/api/licenses/validate`. Los valores mostrados corresponden a `backend/demo_data.py`, no a datos inventados.

- Credenciales en la solicitud de login: `alice@sima-store.test` / `SimaStoreDemo!`.
- Alice tiene únicamente el pedido inicial `5001`, con una licencia ficticia preinstalada.
- En `POST /api/orders` el ejemplo propone `{"game_ids":[1005]}`, un videojuego **que Alice aún no ha comprado** en una instalación limpia. Los IDs y fechas de nuevos pedidos se generan durante la operación y no se falsifican como si fueran valores fijos.
- El campo `token` de login es dinámico; el token real se obtiene ejecutando la petición. Después pulsa **Authorize** en Swagger para utilizarlo.
- Los ejemplos representan la base de demostración **sin modificaciones**. Si ya hiciste compras o personalizaste la base, las respuestas pueden diferir.

## Swagger siempre actualizado

El **contrato fuente** de la tienda son las rutas en `backend/main.py` y los modelos en `backend/models.py`; el del validador está en `backend/license_validator.py`. FastAPI genera automáticamente la interfaz Swagger y el JSON OpenAPI en cada ejecución.

En cambios futuros **se modifican juntos**:

1. Código Python de los endpoints.
2. Modelos de solicitud y respuesta, y códigos de error en OpenAPI.
3. Pruebas del contrato y la funcionalidad.
4. `docs/openapi.json`, exportado desde FastAPI con las nueve operaciones (no redactado a mano).
5. README y datos demo si el cambio los afecta.

Comandos para pruebas y documentación:

```bash
pip install -r requirements-dev.txt
python -m pytest -q
python -m backend.export_openapi
python -m backend.export_openapi --check
```

El workflow de GitHub Actions ejecuta las pruebas y el **modo `--check`**, que falla si el OpenAPI confirmado no corresponde al código Python. La prueba también verifica que existen exactamente las nueve operaciones previstas.

## Migración desde la versión Node.js/TypeScript

Este ZIP **reemplaza** al backend Node.js; no requiere npm ni compilar TypeScript. El cliente Android no necesita cambiar sus rutas o JSON.

La estructura SQLite y el formato `scrypt$<sal>$<hash>` se han conservado para facilitar una futura migración, pero la reutilización de **una base SQLite existente** de la versión Node no ha sido validada extremo a extremo. Para un entorno limpio, inicia con una base de datos nueva. Antes de trasladar datos reales del laboratorio, haz una copia del archivo SQLite y verifica su compatibilidad.

**Estado de validación:** GitHub Actions incluye pruebas Python/OpenAPI y una prueba real de Docker Compose que construye la imagen, inicia FastAPI y verifica los endpoints por HTTP. La instalación en la máquina Kali del usuario requiere comprobación local. **Portadas Android:** el backend entrega las rutas actualizadas de los 20 juegos (`image` apunta a una portada WebP pixel art independiente para cada uno). El cliente Android utiliza un resolvedor de drawables locales que no consume automáticamente estas imágenes HTTP; el frontend deberá actualizarse por separado para mostrarlas. No se modifica `android/` desde el backend.
