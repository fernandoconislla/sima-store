# License validation service (M1)

SIMA Store includes a demo **license validator** in the **same FastAPI app, Docker container, SQLite database, and unified Swagger contract**. The eight existing commercial operations remain unchanged; there are nine documented operations in total.

- **Unified Swagger (store + validator):** `http://localhost:8100/api/docs`
- **Unified OpenAPI:** `http://localhost:8100/api/openapi.json`
- **Legacy validator docs URLs:** Redirect to the unified Swagger/OpenAPI.
- **Endpoint:** `POST /license-validator/api/licenses/validate`
- **Required header:** `X-API-Key: SIMA_LICENSE_VALIDATOR_KEY`
- **Customer JWT:** Not required. The service API key is an independent credential.

Example request (Alice's first preloaded game):

```bash
curl -X POST http://localhost:8100/license-validator/api/licenses/validate \
  -H "Content-Type: application/json" \
  -H "X-API-Key: SIMA_LICENSE_VALIDATOR_KEY" \
  -d '{"game_id":1001,"license_key":"SIMA-00000065-00001389-000003E9"}'
```

Valid response (HTTP 200):

```json
{"valid":true,"game_id":1001,"game_title":"Grand Theft Auto VI"}
```

A nonexistent key or a valid key for a different game returns HTTP 200 with `{"valid":false,"game_id":null,"game_title":null}`. A missing service API key returns HTTP 401; an incorrect one returns HTTP 403; invalid JSON data returns HTTP 422. Values are retrieved from the existing `order_items` and `games` tables. No second database, extra container or exposed port is needed.

The static service key is **intentionally public for the OWASP Mobile M1 lab**. It must not be treated as a production credential. Its extraction from an Android APK is a **separate future exercise**; the backend alone does not prove M1 exploitation. The service validates fictional activation keys only, not genuine commercial licenses.

Swagger includes an actual seeded Alice example for both the validation request and the successful response. The example is generated from the same data that populates SQLite. No separate Swagger is necessary.
