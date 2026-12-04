# Flujo de desarrollo

## Backend

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
python -m pytest -q
python -m app.export_openapi --check
```

## Swagger es parte del contrato

Todo cambio que afecte una ruta, validación, código HTTP o modelo de respuesta requiere:

1. Actualizar `app/main.py` y `app/models.py`.
2. Ampliar las pruebas en `tests/`.
3. Regenerar `docs/openapi.json` con `python -m app.export_openapi`.
4. Actualizar README y ejemplos de consumo del Android cuando corresponda.
5. Ejecutar `python -m pytest -q` y `python -m app.export_openapi --check`.

Las vistas estáticas `/brand/` y `/images/` no son operaciones comerciales y no se listan como endpoints de Swagger.

## Docker en Kali

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
sudo docker compose up --build
```

**Inicio preconfigurado:** la clave JWT educativa está hardcodeada como `LAB_JWT_SECRET` en `app/main.py`. Su valor público es `SIMA_STORE_LAB_JWT_2026_FIXED_KEY_ONLY_FOR_DEMOS`. No se usa `.env`, ni generación automática de secretos, ni un script de arranque. Solo `SEED_DEMO_DATA` es configurable opcionalmente.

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
   |- 8 endpoints de negocio
   |- Swagger automático
   |- recursos estáticos /brand y /images
   \- SQLite en volumen /data
```
