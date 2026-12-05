"""Backend reliability regression tests, preserving intentionally vulnerable labs."""
import importlib
import sqlite3
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from threading import Event

from fastapi.testclient import TestClient
from backend.db import initialize_database
from backend.demo_data import GAMES
from backend.main import create_app
from backend.license_validator import LAB_LICENSE_SERVICE_API_KEY

SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef"


def _login(client):
    response = client.post("/api/auth/login", json={
        "email": "alice@sima-store.test", "password": "SimaStoreDemo!",
    })
    assert response.status_code == 200
    return {"Authorization": "Bearer " + response.json()["token"]}


def test_openapi_31_matches_actual_http_validation_statuses(tmp_path):
    app = create_app(db_path=str(tmp_path / "store.sqlite"), jwt_secret=SECRET,
                     seed_demo_data=True)
    with TestClient(app) as client:
        doc = client.get("/api/openapi.json").json()
        assert doc["openapi"] == "3.1.0"
        assert doc["components"]["schemas"]["Game"]["properties"]["currency"]["const"] == "USD"
        for path, methods in doc["paths"].items():
            for operation in methods.values():
                if path.startswith("/license-validator/"):
                    assert "422" in operation["responses"]
                else:
                    assert "422" not in operation["responses"]
        assert client.get("/api/games?q=").status_code == 400
        auth = _login(client)
        assert client.post("/api/orders", headers=auth, json={"game_ids": []}).status_code == 400
        response = client.post(
            "/license-validator/api/licenses/validate",
            headers={"X-API-Key": LAB_LICENSE_SERVICE_API_KEY},
            json={"game_id": -1, "license_key": "invalid"},
        )
        assert response.status_code == 422
        assert "/api/lab/reset" not in doc["paths"]


def test_purchase_payload_rejects_boolean_float_and_string_ids(tmp_path):
    with TestClient(create_app(db_path=str(tmp_path / "strict.sqlite"),
                               jwt_secret=SECRET, seed_demo_data=True)) as client:
        auth = _login(client)
        for value in (True, 1005.0, "1005"):
            response = client.post("/api/orders", headers=auth, json={"game_ids": [value]})
            assert response.status_code == 400, (value, response.text)
            response = client.post("/api/orders", headers=auth, json={
                "items": [{"game_id": value, "platform": "PS5", "quantity": 1}]
            })
            assert response.status_code == 400, (value, response.text)
        for quantity in (True, 1.0, "1"):
            response = client.post("/api/orders", headers=auth, json={
                "items": [{"game_id": 1005, "platform": "PS5", "quantity": quantity}]
            })
            assert response.status_code == 400, (quantity, response.text)
        assert client.get("/api/games/1005", headers=auth).json()["purchased"] is False


def test_svg_cover_migration_preserves_custom_values_and_licenses(tmp_path):
    db_path = str(tmp_path / "migrate.sqlite")
    initialize_database(db_path, seed_demo_data=True)
    with sqlite3.connect(db_path) as db:
        key = db.execute("SELECT license_key FROM order_items WHERE order_id=5001").fetchone()[0]
        db.execute("UPDATE games SET image=? WHERE id=?", ("/images/ghost-of-yotei.svg", 1010))
        db.execute("UPDATE games SET image=? WHERE id=?", ("/custom/unique.webp", 1011))
        db.execute("UPDATE games SET price_cents=? WHERE id=?", (1234, 1010))
        db.commit()
    initialize_database(db_path, seed_demo_data=True)
    with sqlite3.connect(db_path) as db:
        assert db.execute("SELECT image FROM games WHERE id=1010").fetchone()[0] == GAMES[9][5]
        assert db.execute("SELECT image FROM games WHERE id=1011").fetchone()[0] == "/custom/unique.webp"
        assert db.execute("SELECT price_cents FROM games WHERE id=1010").fetchone()[0] == 1234
        assert db.execute("SELECT license_key FROM order_items WHERE order_id=5001").fetchone()[0] == key
        assert db.execute("SELECT COUNT(*) FROM order_items").fetchone()[0] == 2



def test_migrates_cross_assigned_webp_covers_without_losing_custom_paths(tmp_path):
    db_path = str(tmp_path / "covers.sqlite")
    initialize_database(db_path, seed_demo_data=True)
    canonical = {game[0]: game[5] for game in GAMES}
    with sqlite3.connect(db_path) as db:
        demo_key = db.execute("SELECT license_key FROM order_items WHERE order_id=5001").fetchone()[0]
        # Old volumes can contain a different title's *valid* WebP path.
        db.execute("UPDATE games SET image=? WHERE id=1001", (canonical[1002],))
        db.execute("UPDATE games SET image=? WHERE id=1002", (canonical[1001],))
        # A genuine custom image is not one of the seeded covers.
        db.execute("UPDATE games SET image=? WHERE id=1003", ("/images/my-custom-art.webp",))
        db.execute("UPDATE games SET image=? WHERE id=1004", ("/custom/external-cover.webp",))
        db.commit()

    initialize_database(db_path, seed_demo_data=True)
    initialize_database(db_path, seed_demo_data=True)  # Idempotent on restarts.
    with sqlite3.connect(db_path) as db:
        images = dict(db.execute("SELECT id, image FROM games").fetchall())
        assert images[1001] == canonical[1001]
        assert images[1002] == canonical[1002]
        assert images[1003] == "/images/my-custom-art.webp"
        assert images[1004] == "/custom/external-cover.webp"
        assert db.execute("SELECT license_key FROM order_items WHERE order_id=5001").fetchone()[0] == demo_key
        assert db.execute("SELECT COUNT(*) FROM order_items").fetchone()[0] == 2


def test_reset_cannot_be_bypassed_by_checkout_authenticated_before_reset(tmp_path, monkeypatch):
    store_main = importlib.import_module("backend.main")
    original_transaction = store_main.transaction
    entered = Event()
    proceed = Event()

    def delayed_checkout(path):
        # Pause after JWT authentication but before the checkout write lock.
        entered.set()
        assert proceed.wait(timeout=8), "Checkout was not released after reset"
        return original_transaction(path)

    with TestClient(create_app(db_path=str(tmp_path / "race.sqlite"),
                               jwt_secret=SECRET, seed_demo_data=True)) as client:
        old_auth = _login(client)
        monkeypatch.setattr(store_main, "transaction", delayed_checkout)
        with ThreadPoolExecutor(max_workers=1) as pool:
            pending = pool.submit(
                client.post, "/api/orders",
                headers=old_auth, json={"game_ids": [1005]},
            )
            try:
                assert entered.wait(timeout=8), "Checkout did not reach transaction"
                reset = client.post(
                    "/api/lab/reset",
                    headers={"X-Lab-Reset-Code": "SIMA-LAB-RESET-ONLY-LOCAL-TRAINING"},
                )
                assert reset.status_code == 200, reset.text
            finally:
                proceed.set()
            result = pending.result(timeout=12)
        assert result.status_code == 401, result.text
        new_auth = _login(client)
        assert [o["id"] for o in client.get("/api/orders", headers=new_auth).json()] == [5001]
        assert client.get("/api/games/1005", headers=new_auth).json()["purchased"] is False


def test_deployment_configuration_tracks_sqlite_timeout_and_port():
    compose = Path("compose.yaml").read_text(encoding="utf-8")
    dockerfile = Path("Dockerfile").read_text(encoding="utf-8")
    assert "stop_grace_period: 15s" in compose
    assert "healthcheck:" in compose
    assert "/api/games" in compose
    assert "PORT=8100" in dockerfile
    assert "exec uvicorn backend.main:app" in dockerfile
    assert '$PORT' in dockerfile
