# M1 — Integración Android del validador de licencias (SIMA Store)

**Estado:** integración de código; compilación/ejecución en Android Studio y ataque con JADX/ADB pendientes de validar.

## Servicio existente (NO crear otro backend)

- Backend: `POST /license-validator/api/licenses/validate`
- Cabecera: `X-API-Key: SIMA_LICENSE_VALIDATOR_KEY`
- Cuerpo: `{"game_id":1001,"license_key":"SIMA-00000065-00001389-000003E9"}`
- Respuesta `200`: `valid` true/false, `game_id` y `game_title` cuando hay coincidencia.
- `401` sin credencial; `403` credencial incorrecta; `422` JSON inválido.
- Swagger: `http://localhost:8100/license-validator/api/docs`
- Contrato versionado: `docs/license_validator_openapi.json` del repositorio principal.

## Cliente Android

1. El usuario se autentica con su JWT y sincroniza la biblioteca; M10 cifra una copia local por usuario.
2. Desde **Biblioteca** pulsa **Ver clave**, introduce el PIN (M3) y llega a `ActivationKeyActivity`.
3. Una vez recuperada la licencia local cifrada, la pantalla habilita **Validar licencia**.
4. Al pulsar, `ApiClient.validateLicense()` envía en segundo plano el `game_id` y la clave del juego al servicio mediante la API Key hardcodeada. Se muestra estado válido/inválido/error bajo el botón.
5. Validar es opcional: una falla de red no bloquea ver/copiar claves previamente sincronizadas. No se envía JWT de cliente a este servicio.

`ApiClient.validateLicense()` contiene directamente el literal `SIMA_LICENSE_VALIDATOR_KEY` y lo envía en `X-API-Key`, **defecto M1 intencional**. No confundir con la frase AES de M10. La credencial sigue recuperable mediante JADX.

## Prueba funcional

- Iniciar backend en Kali, configurar IP:8100 en el cliente y autenticar usuario demo.
- Biblioteca → Ver clave → PIN → Validar licencia.
- Validación correcta de una clave adquirida: texto **Licencia válida y registrada**.
- Servicio apagado: mostrar error y conservar la clave visible.
- Una clave no registrada debe responder `valid=false`.

## Prueba M1 independiente

1. Obtener APK del **laboratorio** e inspeccionarlo con JADX. Buscar el método `ApiClient.validateLicense()` y el literal `SIMA_LICENSE_VALIDATOR_KEY`.
2. Sin JWT, consultar el endpoint desde Kali utilizando el valor extraído:

```bash
curl -i -X POST 'http://<IP_DE_KALI>:8100/license-validator/api/licenses/validate' \
  -H 'Content-Type: application/json' \
  -H 'X-API-Key: SIMA_LICENSE_VALIDATOR_KEY' \
  -d '{"game_id":1001,"license_key":"SIMA-00000065-00001389-000003E9"}'
```

3. Repetir sin cabecera (esperado `401`) y con clave incorrecta (esperado `403`).

**Alcance:** demuestra reutilización de credenciales de servicio embebidas; no requiere robar JWT de M9, descifrar fichero M10 ni forzar PIN M3. El servicio **solo verifica licencias ficticias**, no genera nuevas claves ni devuelve secretos de otros usuarios. El laboratorio puede ser explotable aunque el usuario no haya pulsado el botón de validación.

## Swagger

El endpoint, esquema y cabecera ya están implementados en FastAPI. **Sin cambios en OpenAPI/Swagger.** La app Android solo consume el contrato vigente.
