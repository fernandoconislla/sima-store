# Flujo de desarrollo

## Backend

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
export JWT_SECRET="$(openssl rand -hex 32)"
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

**Sin preparación manual de `.env`:** el script `scripts/start.sh` genera `JWT_SECRET` mediante `secrets.token_hex(32)` y lo conserva en `/data/.jwt-secret` dentro del volumen `sima_data`. El arranque posterior usa esa misma clave. Una variable `JWT_SECRET` suministrada expresamente puede sobrescribirla. `.env.example` es una plantilla **opcional**, no un requisito.

`sudo docker compose down` conserva datos y clave. `sudo docker compose down -v` destruye ambos y genera una clave nueva en el próximo arranque.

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
