"""Unified Swagger contract with independent validator credentials; no Android changes."""
from pathlib import Path
from tempfile import TemporaryDirectory

from fastapi.testclient import TestClient

from backend.main import create_app
from backend.license_validator import LAB_LICENSE_SERVICE_API_KEY
from backend.demo_data import DEMO_PASSWORD

TEST_JWT_SECRET = "0123456789abcdef0123456789abcdef"


def test_service_contract_authentication_and_customer_isolation():
    with TemporaryDirectory() as folder:
        with TestClient(create_app(db_path=str(Path(folder) / "sima.sqlite"), jwt_secret=TEST_JWT_SECRET, seed_demo_data=True)) as client:
            base = "/license-validator"
            url = base + "/api/licenses/validate"
            example = {"game_id": 1001, "license_key": "SIMA-00000065-00001389-000003E9"}
            security = {"X-API-Key": LAB_LICENSE_SERVICE_API_KEY}

            # Service credentials are distinct from JWTs and license keys.
            assert client.post(url, json=example).status_code == 401
            assert client.post(url, json=example, headers={"Authorization": "Bearer bad"}).status_code == 401
            assert client.post(url, json=example, headers={"X-API-Key": "invalid"}).status_code == 403
            assert client.post(url, json=example, headers=security).json() == {
                "valid": True, "game_id": 1001, "game_title": client.get("/api/games/1001").json()["title"]
            }
            # Same key, different game: rejected; bogus license also rejected.
            assert client.post(url, json={**example, "game_id": 1002}, headers=security).json() == {
                "valid": False, "game_id": None, "game_title": None
            }
            assert client.post(url, json={"game_id": 1001, "license_key": "NOT-A-KEY"}, headers=security).json()["valid"] is False
            assert client.post(url, json={"game_id": 1001}, headers=security).status_code == 422
            assert client.post(url, json={**example, "game_id": -1}, headers=security).status_code == 422
            assert client.post(url, json={**example, "extra": True}, headers=security).status_code == 422
            # Former validator Swagger URLs redirect to the unified contract.
            docs_alias = client.get(base + "/api/docs", follow_redirects=False)
            assert docs_alias.status_code == 307
            assert docs_alias.headers["location"] == "/api/docs"
            openapi_alias = client.get(base + "/api/openapi.json", follow_redirects=False)
            assert openapi_alias.status_code == 307
            assert openapi_alias.headers["location"] == "/api/openapi.json"
            assert client.get(base + "/api/docs").status_code == 200
            unified = client.get("/api/openapi.json").json()
            assert set(unified["paths"]) == {
                "/api/auth/register", "/api/auth/login", "/api/me", "/api/games",
                "/api/games/{id}", "/api/orders", "/api/library", url
            }
            validator = unified["paths"][url]["post"]
            assert validator["tags"] == ["License Validator"]
            assert validator["security"] == [{"APIKeyHeader": []}]
            assert unified["components"]["securitySchemes"]["APIKeyHeader"]["name"] == "X-API-Key"
            assert unified["components"]["securitySchemes"]["HTTPBearer"]["type"] == "http"
            assert all("APIKeyHeader" not in str(unified["paths"][path]) for path in unified["paths"] if path != url)
            assert sum(m in ("get", "post", "put", "patch", "delete") for p in unified["paths"].values() for m in p) == 9


def test_newly_purchased_key_is_valid_without_redeploy_or_schema_changes():
    with TemporaryDirectory() as folder:
        db_file = str(Path(folder) / "sima.sqlite")
        with TestClient(create_app(db_path=db_file, jwt_secret=TEST_JWT_SECRET, seed_demo_data=True)) as client:
            login = client.post("/api/auth/login", json={
                "email": "alice@sima-store.test", "password": DEMO_PASSWORD
            })
            assert login.status_code == 200
            jwt = {"Authorization": "Bearer " + login.json()["token"]}
            order = client.post("/api/orders", json={"game_ids": [1005]}, headers=jwt)
            assert order.status_code == 201
            license_key = next(game["license_key"] for game in client.get("/api/library", headers=jwt).json() if game["game_id"] == 1005)
            result = client.post("/license-validator/api/licenses/validate",
                                 json={"game_id": 1005, "license_key": license_key},
                                 headers={"X-API-Key": LAB_LICENSE_SERVICE_API_KEY})
            assert result.status_code == 200
            assert result.json() == {"valid": True, "game_id": 1005, "game_title": client.get("/api/games/1005").json()["title"]}
        # The same license remains valid after a process restart.
        with TestClient(create_app(db_path=db_file, jwt_secret=TEST_JWT_SECRET, seed_demo_data=True)) as client:
            result = client.post("/license-validator/api/licenses/validate",
                                 json={"game_id": 1005, "license_key": license_key},
                                 headers={"X-API-Key": LAB_LICENSE_SERVICE_API_KEY})
            assert result.status_code == 200 and result.json()["valid"] is True
