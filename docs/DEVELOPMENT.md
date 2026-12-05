# Flujo de desarrollo

## Backend

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
python -m pytest -q
python -m backend.export_openapi --check
```

## Swagger es parte del contrato

Todo cambio que afecte una ruta, validación, código HTTP o modelo de respuesta requiere:

1. Actualizar `backend/main.py` y `backend/models.py`.
2. Ampliar las pruebas en `tests/`.
3. Regenerar `docs/openapi.json` con `python -m backend.export_openapi`.
4. Actualizar README y ejemplos de consumo del Android cuando corresponda.
5. Ejecutar `python -m pytest -q` y `python -m backend.export_openapi --check`.

Las vistas estáticas `/brand/` y `/images/` no son operaciones comerciales y no se listan como endpoints de Swagger.

## Docker en Kali

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
sudo docker compose up -d --build
```

El contenedor arranca en segundo plano. Consulta los logs con `sudo docker compose logs -f api`; **Ctrl+C solo deja de seguir los logs**, no detiene el backend. Detén el servicio con `sudo docker compose stop` y reinícialo con `sudo docker compose start`. `stop_grace_period: 15s` limita la espera de Docker si Uvicorn no responde, pero no la de un Docker Engine o Kali bloqueados.

**Inicio preconfigurado:** la clave JWT educativa está hardcodeada como `LAB_JWT_SECRET` en `backend/main.py`. Su valor público es `SIMA_STORE_SECRET`. No se usa `.env`, ni generación automática de secretos, ni un script de arranque. Solo `SEED_DEMO_DATA` es configurable opcionalmente.

La imagen usa `exec` para que Uvicorn sea PID 1 y respeta `PORT` (por defecto, `8100`). El `healthcheck` reutiliza `GET /api/games`, sin crear endpoints adicionales. OpenAPI se exporta en versión 3.1.0; los errores de validación comercial son 400 y los del validador M1 son 422.

`sudo docker compose down` mantiene SQLite. `sudo docker compose down -v` destruye los datos del volumen, pero la clave de firma permanece idéntica porque está en el código.

- API: http://localhost:8100
- Swagger: http://localhost:8100/api/docs
- Guía visual: http://localhost:8100/brand/
- Detener: `sudo docker compose down`
- Reinicio completo de los datos de **este proyecto** (destructivo): `sudo docker compose down -v`

## Arquitectura

```text
Cliente Android (Java/XML)  [pendiente]
         |
         v
FastAPI / Python 3.13   :8100
   |- 9 operaciones documentadas (8 comerciales + 1 validador)
   |- Swagger automático
   |- recursos estáticos /brand y /images
   \- SQLite en volumen /data
```


## License validator (unified Swagger)

The educational license validator is an **APIRouter included in the same FastAPI application**, container, and SQLite database. Its endpoint remains `POST /license-validator/api/licenses/validate`, under the **License Validator** tag in the **single Swagger UI** at `http://localhost:8100/api/docs`. Authentication uses the fixed `X-API-Key` header, not the customer JWT. The previous validator docs URLs redirect to the unified UI. See `docs/LICENSE_VALIDATOR.md`.

`python -m backend.export_openapi` now generates **one** `docs/openapi.json` with nine operations and two independent security schemes (`HTTPBearer`, `APIKeyHeader`). The `--check` mode validates this unified snapshot. Keep the original eight commercial routes unchanged.
