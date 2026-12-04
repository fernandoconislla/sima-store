from pathlib import Path
from tempfile import TemporaryDirectory
import re
import sqlite3

from fastapi.testclient import TestClient
import pytest

from app.main import create_app
from app.security import check_password, hash_password

SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
EXPECTED_PATHS = {
    "POST /api/auth/register", "POST /api/auth/login", "GET /api/me",
    "GET /api/games", "GET /api/games/{id}", "POST /api/orders",
    "GET /api/orders", "GET /api/library",
    "POST /license-validator/api/licenses/validate",
}


@pytest.fixture
def client():
    with TemporaryDirectory() as temp:
        app = create_app(db_path=str(Path(temp) / "sima.sqlite"),jwt_secret=SECRET,seed_demo_data=False)
        with TestClient(app) as c:
            yield c


def login(client, email="alice@sima-store.test", password="SimaStoreDemo!"):
    response = client.post("/api/auth/login",json={"email":email,"password":password})
    assert response.status_code == 200, response.text
    return {"Authorization": "Bearer " + response.json()["token"]}


def test_openapi_exactly_nine_operations(client):
    doc = client.get("/api/openapi.json")
    assert doc.status_code == 200
    info = doc.json()
    assert info["openapi"] == "3.0.3"
    assert [tag["name"] for tag in info["tags"]] == ["Authentication","Account","Games","Orders","Library","License Validator"]
    assert info["components"]["schemas"]["Game"]["properties"]["currency"]["const"] == "USD"
    assert info["components"]["schemas"]["Order"]["properties"]["currency"]["const"] == "USD"
    found = {f"{method.upper()} {path}" for path,methods in info["paths"].items()
             for method in methods if method in ("get","post","put","delete","patch")}
    assert found == EXPECTED_PATHS
    assert info['components']['securitySchemes']['APIKeyHeader']['name'] == 'X-API-Key'
    assert info['paths']['/license-validator/api/licenses/validate']['post']['security'] == [{'APIKeyHeader': []}]
    assert info["paths"]["/api/orders"]["post"]["security"]
    assert any(p["name"] == "q" for p in info["paths"]["/api/games"]["get"]["parameters"])
    assert client.get("/api/docs").status_code == 200


def test_registration_auth_catalog_and_checkout(client):
    assert client.get("/api/library").status_code == 401
    r = client.post("/api/auth/register",json={"name":"Ana","email":"ana@example.com","password":"LongPassword!123"})
    assert r.status_code == 201, r.text
    assert r.json() == {"id":1,"name":"Ana","email":"ana@example.com"}
    assert client.post("/api/auth/register",json={"name":"Admin","email":"admin@example.com","password":"Password123!","role":"admin"}).status_code == 400
    assert client.post("/api/auth/register",json={"name":"Ana","email":"ANA@example.com","password":"Password123!"}).status_code == 409
    auth = login(client,"ana@example.com","LongPassword!123")
    assert client.get("/api/me",headers=auth).json()["name"] == "Ana"
    assert len(client.get("/api/games").json()) == 5
    assert {game["currency"] for game in client.get("/api/games").json()} == {"USD"}
    assert [x["id"] for x in client.get("/api/games?q=grand").json()] == [1001]
    assert client.get("/api/games?q=%25").json() == []
    assert client.get("/api/games/99999").status_code == 404
    assert client.get("/api/games/1001").json()["platform"] == "PS5"
    assert client.get("/images/gta-vi.svg").status_code == 200
    assert client.post("/api/orders",json={"game_ids":[1001],"total":0.01},headers=auth).status_code == 400
    order = client.post("/api/orders",json={"game_ids":[1001,1002]},headers=auth)
    assert order.status_code == 201,order.text
    assert order.json()["total"] == 129.8
    assert order.json()["currency"] == "USD"
    assert order.json()["items"][0]["price"] == 79.9
    assert [i["game_id"] for i in order.json()["items"]] == [1001,1002]
    history=client.get("/api/orders",headers=auth).json()
    assert len(history) == 1 and "license_key" not in str(history)
    library=client.get("/api/library",headers=auth).json()
    assert len(library) == 2
    assert re.fullmatch(r"SIMA-[A-F0-9]{8}-[A-F0-9]{8}-[A-F0-9]{8}",library[0]["license_key"])
    assert client.post("/api/orders",json={"game_ids":[1001]},headers=auth).status_code == 409
    assert client.post("/api/orders",json={"game_ids":[1001,1002]},headers={"Authorization":"Bearer invalid"}).status_code == 401
    assert client.post("/api/auth/register",json={"name":"Bob","email":"bob@example.com","password":"Password!123456"}).status_code == 201
    other=login(client,"bob@example.com","Password!123456")
    assert client.get("/api/orders",headers=other).json() == []
    assert client.get("/api/library",headers=other).json() == []


def test_checkout_atomicity(client):
    client.post("/api/auth/register",json={"name":"Eva","email":"eva@example.com","password":"Password!123456"})
    auth=login(client,"eva@example.com","Password!123456")
    result=client.post("/api/orders",json={"game_ids":[1001,999999]},headers=auth)
    assert result.status_code == 404
    assert client.get("/api/orders",headers=auth).json()==[]
    assert client.get("/api/library",headers=auth).json()==[]


def test_seeds_and_idempotent_restart():
    with TemporaryDirectory() as temp:
        filename = str(Path(temp) / "sima.sqlite")
        for i in range(2):
            with TestClient(create_app(db_path=filename,jwt_secret=SECRET,seed_demo_data=True)) as c:
                assert [g["id"] for g in c.get("/api/games").json()] == [1001,1002,1003,1004,1005]
                for email,uid,order_ids,totals,game_ids in [
                    ("alice@sima-store.test",101,[5002,5001],[109.8,79.9],[1002,1003,1001]),
                    ("bob@sima-store.test",102,[5004,5003],[89.8,89.9],[1003,1005,1004]),
                ]:
                    auth=login(c,email)
                    assert c.get("/api/me",headers=auth).json()["id"]==uid
                    orders=c.get("/api/orders",headers=auth).json()
                    assert [o["id"] for o in orders]==order_ids
                    assert [o["total"] for o in orders]==totals
                    assert all(o["currency"] == "USD" for o in orders)
                    library=c.get("/api/library",headers=auth).json()
                    assert [g["game_id"] for g in library]==game_ids
                    assert len({g["license_key"] for g in library})==3
            with sqlite3.connect(filename) as db:
                assert db.execute("select count(*) from users").fetchone()[0]==2
                assert db.execute("select count(*) from orders").fetchone()[0]==4
                assert db.execute("select count(*) from order_items").fetchone()[0]==6


def test_scrypt_roundtrip_compatible_format():
    digest=hash_password("hello-world")
    assert check_password("hello-world",digest)
    assert not check_password("wrong",digest)


def test_hardcoded_lab_jwt_secret_is_used_by_default():
    from app.main import LAB_JWT_SECRET
    from app.security import parse_token
    assert LAB_JWT_SECRET == "SIMA_STORE_SECRET"
    with TemporaryDirectory() as directory:
        app = create_app(db_path=str(Path(directory) / "sima.sqlite"), seed_demo_data=True)
        with TestClient(app) as c:
            response = c.post("/api/auth/login", json={
                "email": "alice@sima-store.test",
                "password": "SimaStoreDemo!",
            })
            assert response.status_code == 200
            token = response.json()["token"]
            assert parse_token(token, LAB_JWT_SECRET) == 101


def test_public_catalog_validates_present_jwt_before_serving_data(client):
    import jwt
    from datetime import datetime, timedelta, timezone

    client.post("/api/auth/register", json={
        "name": "Ana", "email": "ana@example.com", "password": "LongPassword!123"
    })
    auth = login(client, "ana@example.com", "LongPassword!123")
    paths = ("/api/games", "/api/games/1001")
    for path in paths:
        assert client.get(path).status_code == 200
        assert client.get(path, headers=auth).status_code == 200
        assert client.get(path, headers={"Authorization": "Bearer invalid"}).status_code == 401
        assert client.get(path, headers={"Authorization": "Basic test"}).status_code == 401
        assert client.get(path, headers={"Authorization": ""}).status_code == 401
        expired = jwt.encode({
            "sub": "1", "exp": datetime.now(timezone.utc) - timedelta(minutes=1)
        }, SECRET, algorithm="HS256")
        assert client.get(path, headers={"Authorization": f"Bearer {expired}"}).status_code == 401
        other_secret = jwt.encode({
            "sub": "1", "exp": datetime.now(timezone.utc) + timedelta(hours=1)
        }, "not-the-real-signing-key", algorithm="HS256")
        assert client.get(path, headers={"Authorization": f"Bearer {other_secret}"}).status_code == 401
        unknown_user = jwt.encode({
            "sub": "99999", "exp": datetime.now(timezone.utc) + timedelta(hours=1)
        }, SECRET, algorithm="HS256")
        assert client.get(path, headers={"Authorization": f"Bearer {unknown_user}"}).status_code == 401


def test_openapi_marks_catalog_authorization_optional(client):
    paths = client.get("/api/openapi.json").json()["paths"]
    for name in ("/api/games", "/api/games/{id}"):
        operation = paths[name]["get"]
        assert {"HTTPBearer": []} in operation["security"]
        assert {} in operation["security"]
        assert "401" in operation["responses"]


def test_migrate_legacy_demo_password_without_resetting_custom_password():
    from app.demo_data import DEMO_PASSWORD
    from app.db import initialize_database
    assert DEMO_PASSWORD == "SimaStoreDemo!"
    with TemporaryDirectory() as temp:
        filename = str(Path(temp) / "sima.sqlite")
        initialize_database(filename, seed_demo_data=True)
        # Simulate an existing installation with Alice's old demo credential
        # and a different password deliberately assigned to Bob.
        with sqlite3.connect(filename) as db:
            db.execute("UPDATE users SET password_hash=? WHERE email=?",
                       (hash_password("SimaDemo2026!"), "alice@sima-store.test"))
            db.execute("UPDATE users SET password_hash=? WHERE email=?",
                       (hash_password("BobCustomDemo!"), "bob@sima-store.test"))
            db.commit()
        initialize_database(filename, seed_demo_data=True)
        initialize_database(filename, seed_demo_data=True)
        with TestClient(create_app(db_path=filename, jwt_secret=SECRET,
                                   seed_demo_data=True)) as c:
            assert c.post("/api/auth/login", json={
                "email": "alice@sima-store.test", "password": "SimaStoreDemo!"
            }).status_code == 200
            assert c.post("/api/auth/login", json={
                "email": "alice@sima-store.test", "password": "SimaDemo2026!"
            }).status_code == 401
            assert c.post("/api/auth/login", json={
                "email": "bob@sima-store.test", "password": "BobCustomDemo!"
            }).status_code == 200
            assert c.post("/api/auth/login", json={
                "email": "bob@sima-store.test", "password": "SimaStoreDemo!"
            }).status_code == 401
            assert len(c.get("/api/games").json()) == 5


def test_store_currency_language_and_legacy_description_migration(client):
    from app.db import initialize_database

    games = client.get("/api/games").json()
    assert len(games) == 5
    assert [g["title"] for g in games] == ["Grand Theft Auto VI","Call of Duty: Modern Warfare 4","Resident Evil Requiem","Marvel's Wolverine","EA SPORTS FC 27"]
    assert all(client.get("/api/games/" + str(g["id"])).json()["platform"] == "PS5" for g in games)
    assert all(g["currency"] == "USD" for g in games)
    detail = client.get("/api/games/1001").json()
    assert detail["description"] == "Explore Vice City and the state of Leonida in Rockstar's open-world crime adventure."
    assert client.get("/api/games/99999").json()["message"] == "Game not found"
    assert client.get("/api/me").json()["message"] == "Sign in to continue"
    assert client.post("/api/auth/login", json={
        "email":"alice@sima-store.test", "password":"wrong"
    }).json()["message"] == "Invalid email or password"
    with TemporaryDirectory() as temp:
        path = str(Path(temp) / "sima.sqlite")
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            db.execute("UPDATE games SET description=? WHERE id=1001",
                       ("Una aventura de ciencia ficción en una metrópolis iluminada por neones.",))
            db.execute("UPDATE games SET description=? WHERE id=1002", ("Custom description",))
            db.commit()
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            assert db.execute("SELECT description FROM games WHERE id=1001").fetchone()[0] == detail["description"]
            assert db.execute("SELECT description FROM games WHERE id=1002").fetchone()[0] == "Custom description"




def test_catalog_migration_preserves_orders_and_custom_descriptions():
    from app.db import initialize_database
    from app.demo_data import GAMES
    with TemporaryDirectory() as directory:
        path = str(Path(directory) / "store.sqlite")
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            db.execute("""UPDATE games SET title='Neon Protocol',
                description='A sci-fi adventure in a neon-lit metropolis.',
                image='/images/neon-protocol.svg', platform='PC' WHERE id=1001""")
            db.execute("""UPDATE games SET title='Void Runner',
                description='Custom description', image='/images/void-runner.svg',
                platform='PC' WHERE id=1002""")
            db.execute("UPDATE order_items SET title='Neon Protocol' WHERE game_id=1001")
            db.execute("UPDATE order_items SET title='Void Runner' WHERE game_id=1002")
            db.commit()
        initialize_database(path, seed_demo_data=True)
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            db.row_factory = sqlite3.Row
            catalog = db.execute("SELECT * FROM games ORDER BY id").fetchall()
            assert [row["title"] for row in catalog] == [g[1] for g in GAMES]
            assert catalog[0]["description"] == GAMES[0][2]
            assert catalog[0]["image"] == GAMES[0][5]
            assert catalog[1]["description"] == "Custom description"
            assert catalog[1]["platform"] == "PS5"
            assert [(r["id"], r["total_cents"]) for r in db.execute(
                "SELECT id,total_cents FROM orders ORDER BY id"
            )] == [(5001,7990),(5002,10980),(5003,8990),(5004,8980)]
            items = db.execute("SELECT game_id,title,license_key FROM order_items").fetchall()
            assert len(items) == 6
            assert all(r["title"] == GAMES[r["game_id"]-1001][1] for r in items)
            assert all(r["license_key"].startswith("SIMA-") for r in items)
        with TestClient(create_app(db_path=path,jwt_secret=SECRET,seed_demo_data=True)) as client:
            data = client.get("/api/library",headers=login(client)).json()
            assert {x["title"] for x in data} == {
                "Grand Theft Auto VI", "Call of Duty: Modern Warfare 4",
                "Resident Evil Requiem"}


def test_alice_swagger_examples_match_fresh_seeded_responses():
    """No imaginary values: the contract matches actual seeded Alice data."""
    from app.demo_examples import (
        ALICE_LOGIN_EXAMPLE, ALICE_PROFILE_EXAMPLE, ALICE_CATALOG_EXAMPLE,
        ALICE_GAME_DETAIL_EXAMPLE, ALICE_ORDERS_EXAMPLE,
        ALICE_LIBRARY_EXAMPLE, ALICE_NEW_ORDER_EXAMPLE,
        ALICE_LICENSE_REQUEST_EXAMPLE, ALICE_LICENSE_RESULT_EXAMPLE,
    )
    from app.license_validator import LAB_LICENSE_SERVICE_API_KEY

    with TemporaryDirectory() as directory:
        app = create_app(db_path=str(Path(directory) / "db.sqlite"),
                         jwt_secret=SECRET, seed_demo_data=True)
        with TestClient(app) as c:
            spec = c.get("/api/openapi.json").json()["paths"]
            def response(path, method="get", code="200"):
                return spec[path][method]["responses"][code]["content"]["application/json"]["example"]
            def request(path):
                return spec[path]["post"]["requestBody"]["content"]["application/json"]["example"]

            assert request("/api/auth/login") == ALICE_LOGIN_EXAMPLE
            login_response = c.post("/api/auth/login", json=ALICE_LOGIN_EXAMPLE)
            assert login_response.status_code == 200
            auth = {"Authorization": "Bearer " + login_response.json()["token"]}
            assert response("/api/me") == ALICE_PROFILE_EXAMPLE == c.get("/api/me", headers=auth).json()
            assert response("/api/games") == ALICE_CATALOG_EXAMPLE == c.get("/api/games").json()
            assert response("/api/games/{id}") == ALICE_GAME_DETAIL_EXAMPLE == c.get("/api/games/1001").json()
            assert response("/api/orders") == ALICE_ORDERS_EXAMPLE == c.get("/api/orders", headers=auth).json()
            assert response("/api/library") == ALICE_LIBRARY_EXAMPLE == c.get("/api/library", headers=auth).json()

            assert request("/api/orders") == ALICE_NEW_ORDER_EXAMPLE == {"game_ids": [1005]}
            assert all(gid not in [item["game_id"] for item in ALICE_LIBRARY_EXAMPLE]
                       for gid in ALICE_NEW_ORDER_EXAMPLE["game_ids"])
            validator = "/license-validator/api/licenses/validate"
            assert request(validator) == ALICE_LICENSE_REQUEST_EXAMPLE
            assert response(validator, method="post") == ALICE_LICENSE_RESULT_EXAMPLE
            actual = c.post(validator, json=ALICE_LICENSE_REQUEST_EXAMPLE,
                            headers={"X-API-Key": LAB_LICENSE_SERVICE_API_KEY})
            assert actual.status_code == 200 and actual.json() == ALICE_LICENSE_RESULT_EXAMPLE

            # The seeded records must stay valid and a sample checkout must work.
            purchase = c.post("/api/orders", headers=auth, json=ALICE_NEW_ORDER_EXAMPLE)
            assert purchase.status_code == 201
            assert purchase.json()["items"][0]["game_id"] == 1005
