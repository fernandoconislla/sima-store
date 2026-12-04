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
    assert "PurchaseLine" in info["components"]["schemas"]
    assert "GameOffer" in info["components"]["schemas"]
    assert info["components"]["schemas"]["Game"]["properties"]["purchased"]["type"] == "boolean"
    assert info["components"]["schemas"]["GameDetail"]["properties"]["purchased"]["type"] == "boolean"
    assert info["components"]["schemas"]["PurchaseLine"]["properties"]["quantity"]["maximum"] == 1


def test_registration_auth_catalog_and_checkout(client):
    assert client.get("/api/library").status_code == 401
    r = client.post("/api/auth/register",json={"name":"Ana","email":"ana@example.com","password":"LongPassword!123"})
    assert r.status_code == 201, r.text
    assert r.json() == {"id":1,"name":"Ana","email":"ana@example.com"}
    assert client.post("/api/auth/register",json={"name":"Admin","email":"admin@example.com","password":"Password123!","role":"admin"}).status_code == 400
    assert client.post("/api/auth/register",json={"name":"Ana","email":"ANA@example.com","password":"Password123!"}).status_code == 409
    auth = login(client,"ana@example.com","LongPassword!123")
    assert client.get("/api/me",headers=auth).json() == {
        "id": 1, "name": "Ana", "email": "ana@example.com",
        "phone": None, "billing_address": None,
        "date_of_birth": None, "last_login_ip": None,
    }
    assert len(client.get("/api/games").json()) == 5
    assert {game["currency"] for game in client.get("/api/games").json()} == {"USD"}
    assert [x["id"] for x in client.get("/api/games?q=grand").json()] == [1001]
    assert client.get("/api/games?q=%25").json() == []
    assert client.get("/api/games/99999").status_code == 404
    assert client.get("/api/games/1001").json()["platform"] == "PS5"
    assert client.get("/api/games/1001").json()["offers"][0]["available"] == 10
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
    repeat = client.post("/api/orders",json={"game_ids":[1001]},headers=auth)
    assert repeat.status_code == 409
    assert repeat.json() == {"error": "GAME_ALREADY_PURCHASED", "message": "You already own this game."}
    assert len({x["license_key"] for x in client.get("/api/library",headers=auth).json()}) == 2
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
                    ("alice@sima-store.test",101,[5001],[79.9],[1001]),
                    ("bob@sima-store.test",102,[5003],[89.9],[1004]),
                ]:
                    auth=login(c,email)
                    assert c.get("/api/me",headers=auth).json()["id"]==uid
                    orders=c.get("/api/orders",headers=auth).json()
                    assert [o["id"] for o in orders]==order_ids
                    assert [o["total"] for o in orders]==totals
                    assert all(o["currency"] == "USD" for o in orders)
                    library=c.get("/api/library",headers=auth).json()
                    assert [g["game_id"] for g in library]==game_ids
                    assert len({g["license_key"] for g in library})==1
                    assert len(orders) == len(library) == 1
                    assert len(orders[0]["items"]) == 1
            with sqlite3.connect(filename) as db:
                assert db.execute("select count(*) from users").fetchone()[0]==2
                assert db.execute("select count(*) from orders").fetchone()[0]==2
                assert db.execute("select count(*) from order_items").fetchone()[0]==2


def test_historical_demo_orders_and_custom_purchases_are_preserved():
    from app.db import initialize_database
    from app.demo_data import GAMES, LEGACY_EXTRA_DEMO_ORDERS

    with TemporaryDirectory() as temp:
        path = str(Path(temp) / "sima.sqlite")
        initialize_database(path, seed_demo_data=True)
        catalog = {game[0]: (game[1], game[4]) for game in GAMES}
        with sqlite3.connect(path) as db:
            for order_id, email, game_ids, created_at in LEGACY_EXTRA_DEMO_ORDERS:
                user_id = 101 if email == "alice@sima-store.test" else 102
                total = sum(catalog[gid][1] for gid in game_ids)
                db.execute(
                    "INSERT INTO orders (id,user_id,total_cents,created_at) VALUES (?,?,?,?)",
                    (order_id, user_id, total, created_at),
                )
                for game_id in game_ids:
                    title, price = catalog[game_id]
                    db.execute(
                        "INSERT INTO order_items (order_id,game_id,title,price_cents,license_key) "
                        "VALUES (?,?,?,?,?)",
                        (order_id, game_id, title, price,
                         f"SIMA-{user_id:08X}-{order_id:08X}-{game_id:08X}"),
                    )
            # A user-created order must survive the seed migration.
            db.execute(
                "INSERT INTO orders (id,user_id,total_cents,created_at) VALUES (?,?,?,?)",
                (6001, 101, 2990, "2026-12-03T11:00:00Z"),
            )
            db.execute(
                "INSERT INTO order_items (order_id,game_id,title,price_cents,license_key) "
                "VALUES (?,?,?,?,?)",
                (6001, 1005, catalog[1005][0], 2990, "SIMA-00000065-00001771-000003ED"),
            )
            db.commit()

        initialize_database(path, seed_demo_data=True)
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            assert [r[0] for r in db.execute("SELECT id FROM orders ORDER BY id")] == [5001, 5002, 5003, 5004, 6001]
            assert db.execute("SELECT COUNT(*) FROM order_items").fetchone()[0] == 7
            assert db.execute("SELECT COUNT(*) FROM order_items WHERE order_id=6001").fetchone()[0] == 1
        with TestClient(create_app(db_path=path, jwt_secret=SECRET, seed_demo_data=True)) as c:
            alice_orders = c.get("/api/orders", headers=login(c)).json()
            bob_orders = c.get("/api/orders", headers=login(c, "bob@sima-store.test")).json()
            assert [o["id"] for o in alice_orders] == [6001, 5002, 5001]
            assert [o["id"] for o in bob_orders] == [5004, 5003]


def test_catalog_purchased_flags_single_license_and_atomic_checkout():
    from app.license_validator import LAB_LICENSE_SERVICE_API_KEY
    with TemporaryDirectory() as directory:
        path = str(Path(directory) / "sima.sqlite")
        with TestClient(create_app(db_path=path, jwt_secret=SECRET, seed_demo_data=True)) as c:
            alice = login(c)
            bob = login(c, "bob@sima-store.test")
            assert all(x["purchased"] is False for x in c.get("/api/games").json())
            assert c.get("/api/games/1001").json()["purchased"] is False
            assert {x["id"] for x in c.get("/api/games",headers=alice).json() if x["purchased"]} == {1001}
            assert {x["id"] for x in c.get("/api/games",headers=bob).json() if x["purchased"]} == {1004}
            assert c.get("/api/games/1001",headers=alice).json()["purchased"] is True
            assert c.get("/api/games/1001",headers=bob).json()["purchased"] is False
            assert c.get("/api/games?q=Grand",headers=alice).json()[0]["purchased"] is True
            assert c.get("/api/games?q=Grand").json()[0]["purchased"] is False

            first_orders = c.get("/api/orders",headers=alice).json()
            first_library = c.get("/api/library",headers=alice).json()
            first_stock = c.get("/api/games/1001").json()["offers"]
            for payload in (
                {"game_ids":[1001]},
                {"items":[{"game_id":1001,"platform":"Xbox Series X|S","quantity":1}]},
                {"game_ids":[1002,1001]},
            ):
                rejected = c.post("/api/orders",headers=alice,json=payload)
                assert rejected.status_code == 409, rejected.text
                assert rejected.json() == {
                    "error":"GAME_ALREADY_PURCHASED",
                    "message":"You already own this game."
                }
            for payload in (
                {"game_ids":[1002,1002]},
                {"items":[{"game_id":1002,"platform":"PS5","quantity":2}]},
                {"items":[
                    {"game_id":1002,"platform":"PS5","quantity":1},
                    {"game_id":1002,"platform":"PC","quantity":1}
                ]},
            ):
                assert c.post("/api/orders",headers=alice,json=payload).status_code == 400
            assert c.get("/api/orders",headers=alice).json() == first_orders
            assert c.get("/api/library",headers=alice).json() == first_library
            assert c.get("/api/games/1001").json()["offers"] == first_stock

            # A new purchase on Xbox prevents repurchase on PS5.
            purchase = c.post("/api/orders",headers=alice,json={"items":[
                {"game_id":1002,"platform":"Xbox Series X|S","quantity":1}
            ]})
            assert purchase.status_code == 201, purchase.text
            assert purchase.json()["total"] == 49.9
            assert len(purchase.json()["items"]) == 1
            assert purchase.json()["items"][0]["platform"] == "Xbox Series X|S"
            assert c.get("/api/games/1002",headers=alice).json()["purchased"] is True
            assert next(x for x in c.get("/api/games",headers=alice).json() if x["id"]==1002)["purchased"] is True
            orders = c.get("/api/orders",headers=alice).json()
            library = c.get("/api/library",headers=alice).json()
            offers = c.get("/api/games/1002").json()["offers"]
            blocked = c.post("/api/orders",headers=alice,json={"items":[
                {"game_id":1002,"platform":"PS5","quantity":1}
            ]})
            assert blocked.status_code == 409
            assert blocked.json()["error"] == "GAME_ALREADY_PURCHASED"
            assert c.get("/api/orders",headers=alice).json() == orders
            assert c.get("/api/library",headers=alice).json() == library
            assert c.get("/api/games/1002").json()["offers"] == offers
            for game_id in (1001,1002):
                lic = next(x for x in library if x["game_id"]==game_id)
                valid = c.post("/license-validator/api/licenses/validate",
                               headers={"X-API-Key":LAB_LICENSE_SERVICE_API_KEY},
                               json={"game_id":game_id,"license_key":lic["license_key"]})
                assert valid.status_code == 200 and valid.json()["valid"] is True

            # Stock is checked for unowned titles and a failing cart is atomic.
            with sqlite3.connect(path) as db:
                db.execute("UPDATE game_offers SET stock_total=0 WHERE game_id=1003 AND platform='PS5'")
                db.commit()
            stock_before = c.get("/api/games/1005").json()["offers"]
            no_stock = c.post("/api/orders",headers=alice,json={"game_ids":[1005,1003]})
            assert no_stock.status_code == 409
            assert no_stock.json()["error"] == "INSUFFICIENT_LICENSE_STOCK"
            assert c.get("/api/orders",headers=alice).json() == orders
            assert c.get("/api/library",headers=alice).json() == library
            assert c.get("/api/games/1005").json()["offers"] == stock_before
            # Ownership is scoped to user, not global stock or another owner.
            other_user = c.post("/api/orders",headers=bob,json={"game_ids":[1001]})
            assert other_user.status_code == 201
            assert c.get("/api/games/1001",headers=bob).json()["purchased"] is True


def test_historical_duplicate_licenses_are_preserved_and_trigger_blocks_new_ones():
    from app.db import initialize_database
    with TemporaryDirectory() as directory:
        path = str(Path(directory) / "historical.sqlite")
        initialize_database(path, seed_demo_data=True)
        historical_key = "SIMA-00000065-00002000-000003E9"
        with sqlite3.connect(path) as db:
            # Simulate licenses created before the purchase restriction.
            db.execute("DROP TRIGGER trg_one_purchase_per_user_game")
            db.execute("INSERT INTO orders (id,user_id,total_cents,created_at) VALUES (?,?,?,?)",
                       (8192,101,7990,"2026-12-01T20:00:00Z"))
            db.execute("""INSERT INTO order_items
                (order_id,game_id,platform,title,price_cents,license_key)
                VALUES (?,?,?,?,?,?)""",
                (8192,1001,"Xbox Series X|S","Grand Theft Auto VI",7990,historical_key))
            db.commit()
        initialize_database(path, seed_demo_data=True)
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            assert db.execute("""SELECT COUNT(*) FROM order_items oi
                JOIN orders o ON o.id=oi.order_id
                WHERE o.user_id=101 AND oi.game_id=1001""").fetchone()[0] == 2
            assert db.execute("SELECT license_key FROM order_items WHERE order_id=8192").fetchone()[0] == historical_key
            assert db.execute("SELECT 1 FROM sqlite_master WHERE type='trigger' AND name='trg_one_purchase_per_user_game'").fetchone()
            db.execute("INSERT INTO orders (id,user_id,total_cents,created_at) VALUES (?,?,?,?)",
                       (8193,101,7990,"2026-12-01T21:00:00Z"))
            with pytest.raises(sqlite3.IntegrityError, match="GAME_ALREADY_PURCHASED"):
                db.execute("""INSERT INTO order_items
                    (order_id,game_id,platform,title,price_cents,license_key)
                    VALUES (?,?,?,?,?,?)""",
                    (8193,1001,"PS5","Grand Theft Auto VI",7990,"SIMA-NEW-FORBIDDEN-KEY"))
            db.rollback()
        with TestClient(create_app(db_path=path,jwt_secret=SECRET,seed_demo_data=True)) as c:
            alice = login(c)
            assert c.get("/api/games/1001",headers=alice).json()["purchased"] is True
            assert len([x for x in c.get("/api/library",headers=alice).json() if x["game_id"]==1001]) == 2
            before = c.get("/api/orders",headers=alice).json()
            rejected = c.post("/api/orders",headers=alice,json={"game_ids":[1001]})
            assert rejected.status_code == 409 and rejected.json()["error"] == "GAME_ALREADY_PURCHASED"
            assert c.get("/api/orders",headers=alice).json() == before


def test_simultaneous_checkouts_cannot_duplicate_purchases():
    from concurrent.futures import ThreadPoolExecutor
    with TemporaryDirectory() as directory:
        path = str(Path(directory) / "concurrent.sqlite")
        with TestClient(create_app(db_path=path,jwt_secret=SECRET,seed_demo_data=True)) as c:
            auth = login(c)
            with ThreadPoolExecutor(max_workers=4) as pool:
                responses = list(pool.map(
                    lambda _: c.post("/api/orders",headers=auth,json={"game_ids":[1005]}),
                    range(4)
                ))
            assert sorted(r.status_code for r in responses) == [201,409,409,409]
            assert all(r.json() == {"error":"GAME_ALREADY_PURCHASED",
                                   "message":"You already own this game."}
                       for r in responses if r.status_code == 409)
            assert sum(x["game_id"]==1005 for x in c.get("/api/library",headers=auth).json()) == 1
            with sqlite3.connect(path) as db:
                assert db.execute("""SELECT COUNT(*) FROM order_items oi
                    JOIN orders o ON o.id=oi.order_id
                    WHERE o.user_id=101 AND oi.game_id=1005""").fetchone()[0] == 1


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
            )] == [(5001,7990),(5003,8990)]
            items = db.execute("SELECT game_id,title,license_key FROM order_items").fetchall()
            assert len(items) == 2
            assert all(r["title"] == GAMES[r["game_id"]-1001][1] for r in items)
            assert all(r["license_key"].startswith("SIMA-") for r in items)
        with TestClient(create_app(db_path=path,jwt_secret=SECRET,seed_demo_data=True)) as client:
            data = client.get("/api/library",headers=login(client)).json()
            assert {x["title"] for x in data} == {"Grand Theft Auto VI"}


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
            assert response("/api/games") == ALICE_CATALOG_EXAMPLE == c.get("/api/games",headers=auth).json()
            assert response("/api/games/{id}") == ALICE_GAME_DETAIL_EXAMPLE == c.get("/api/games/1001",headers=auth).json()
            assert response("/api/orders") == ALICE_ORDERS_EXAMPLE == c.get("/api/orders", headers=auth).json()
            assert response("/api/library") == ALICE_LIBRARY_EXAMPLE == c.get("/api/library", headers=auth).json()

            assert request("/api/orders") == ALICE_NEW_ORDER_EXAMPLE == {
                "items": [{"game_id": 1005, "platform": "PS5", "quantity": 1}]
            }
            validator = "/license-validator/api/licenses/validate"
            assert request(validator) == ALICE_LICENSE_REQUEST_EXAMPLE
            assert response(validator, method="post") == ALICE_LICENSE_RESULT_EXAMPLE
            actual = c.post(validator, json=ALICE_LICENSE_REQUEST_EXAMPLE,
                            headers={"X-API-Key": LAB_LICENSE_SERVICE_API_KEY})
            assert actual.status_code == 200 and actual.json() == ALICE_LICENSE_RESULT_EXAMPLE

            # The seeded records must stay valid and a sample checkout must work.
            purchase = c.post("/api/orders", headers=auth, json=ALICE_NEW_ORDER_EXAMPLE)
            assert purchase.status_code == 201
            assert [item["game_id"] for item in purchase.json()["items"]] == [1005]
            assert len({x["license_key"] for x in c.get("/api/library",headers=auth).json()}) == 2


def test_m6_profile_owner_isolation_and_exact_seven_fields():
    import jwt
    from datetime import datetime, timedelta, timezone
    from app.demo_data import DEMO_PROFILES

    expected = {
        "alice@sima-store.test": {
            "id": 101, "name": "Alice Johnson", "email": "alice@sima-store.test",
            **DEMO_PROFILES["alice@sima-store.test"],
        },
        "bob@sima-store.test": {
            "id": 102, "name": "Bob Smith", "email": "bob@sima-store.test",
            **DEMO_PROFILES["bob@sima-store.test"],
        },
    }
    assert expected["alice@sima-store.test"] == {
        "id": 101, "name": "Alice Johnson", "email": "alice@sima-store.test",
        "phone": "+1-202-555-0142",
        "billing_address": "100 Demo Street, Seattle",
        "date_of_birth": "1995-06-15",
        "last_login_ip": "192.0.2.10",
    }
    with TemporaryDirectory() as directory:
        with TestClient(create_app(db_path=str(Path(directory) / "sima.sqlite"),
                                   jwt_secret=SECRET, seed_demo_data=True)) as client:
            assert client.get("/api/me").status_code == 401
            assert client.get("/api/me", headers={"Authorization": "Bearer invalid"}).status_code == 401
            for email, expected_profile in expected.items():
                auth = login(client, email)
                response = client.get("/api/me", headers=auth)
                assert response.status_code == 200
                assert response.json() == expected_profile
                assert set(response.json()) == {
                    "id", "name", "email", "phone", "billing_address",
                    "date_of_birth", "last_login_ip",
                }
                assert all(value is not None for value in response.json().values())
                assert expected_profile["email"] != next(
                    other for other in expected if other != email
                )
                # A valid, user-bound JWT can only retrieve its own profile.
                assert client.get("/api/me", headers=auth).json()["email"] == email
                assert client.get("/api/me", headers=auth).json()["last_login_ip"] == expected_profile["last_login_ip"]
                # Three-field registration contract remains unchanged.
                assert "phone" not in client.get("/api/games/1001").json()
            expired = jwt.encode(
                {"sub": "101", "exp": datetime.now(timezone.utc) - timedelta(minutes=1)},
                SECRET, algorithm="HS256",
            )
            assert client.get("/api/me", headers={"Authorization": "Bearer " + expired}).status_code == 401
            schema = client.get("/api/openapi.json").json()
            properties = schema["components"]["schemas"]["UserProfile"]["properties"]
            assert set(properties) == set(expected["alice@sima-store.test"])
            assert set(schema["components"]["schemas"]["UserProfile"]["required"]) == set(properties)
            assert schema["paths"]["/api/me"]["get"]["security"] == [{"HTTPBearer": []}]
            assert schema["paths"]["/api/me"]["get"]["responses"]["200"]["content"]["application/json"]["example"] == expected["alice@sima-store.test"]
            assert schema["paths"]["/api/auth/register"]["post"]["responses"]["201"]["content"]["application/json"]["schema"]["$ref"] == "#/components/schemas/User"


def test_m6_existing_database_migration_is_idempotent_and_preserves_custom_data():
    from app.db import initialize_database, SCHEMA
    from app.demo_data import DEMO_PROFILES
    from app.security import hash_password
    with TemporaryDirectory() as directory:
        path = str(Path(directory) / "legacy.sqlite")
        # Recreate pre-M6 schema, without the four new SQLite columns.
        old_schema = SCHEMA.replace(
            "    created_at TEXT NOT NULL,\n    phone TEXT,\n    billing_address TEXT,\n    date_of_birth TEXT,\n    last_login_ip TEXT",
            "    created_at TEXT NOT NULL",
        )
        assert old_schema != SCHEMA
        with sqlite3.connect(path) as db:
            db.executescript(old_schema)
            db.execute(
                "INSERT INTO users (id,name,email,password_hash,created_at) VALUES (101,?,?,?,?)",
                ("Alice", "alice@sima-store.test", hash_password("SimaStoreDemo!"), "2026-01-01T00:00:00Z"),
            )
            db.execute(
                "INSERT INTO users (id,name,email,password_hash,created_at) VALUES (102,?,?,?,?)",
                ("Custom Bob", "bob@sima-store.test", hash_password("BobCustomDemo!"), "2026-01-01T00:00:00Z"),
            )
            db.commit()
        initialize_database(path, seed_demo_data=True)
        with sqlite3.connect(path) as db:
            # A custom profile value should survive subsequent restarts.
            db.execute("UPDATE users SET phone=? WHERE email=?", ("+1-202-555-0199", "bob@sima-store.test"))
            db.commit()
        initialize_database(path, seed_demo_data=True)
        initialize_database(path, seed_demo_data=True)
        with TestClient(create_app(db_path=path, jwt_secret=SECRET, seed_demo_data=True)) as client:
            alice = client.get("/api/me", headers=login(client)).json()
            assert alice["name"] == "Alice Johnson"
            assert {field: alice[field] for field in DEMO_PROFILES["alice@sima-store.test"]} == DEMO_PROFILES["alice@sima-store.test"]
            bob = client.get("/api/me", headers=login(client, "bob@sima-store.test", "BobCustomDemo!")).json()
            assert bob["name"] == "Custom Bob"
            assert bob["phone"] == "+1-202-555-0199"
            for field in ("billing_address", "date_of_birth", "last_login_ip"):
                assert bob[field] == DEMO_PROFILES["bob@sima-store.test"][field]
            assert [order["id"] for order in client.get("/api/orders", headers=login(client)).json()] == [5001]
            with sqlite3.connect(path) as db:
                columns = {row[1] for row in db.execute("PRAGMA table_info(users)")}
                assert {"phone", "billing_address", "date_of_birth", "last_login_ip"} <= columns
                assert db.execute("SELECT COUNT(*) FROM users").fetchone()[0] == 2
                assert db.execute("SELECT COUNT(*) FROM orders").fetchone()[0] == 2
                assert db.execute("SELECT COUNT(*) FROM order_items").fetchone()[0] == 2


def test_m6_no_demo_seeding_and_new_registration_have_null_optional_profile():
    from app.db import initialize_database
    with TemporaryDirectory() as directory:
        db_file = str(Path(directory) / "store.sqlite")
        initialize_database(db_file, seed_demo_data=False)
        with TestClient(create_app(db_path=db_file, jwt_secret=SECRET, seed_demo_data=False)) as client:
            assert client.post("/api/auth/login", json={
                "email": "alice@sima-store.test", "password": "SimaStoreDemo!"
            }).status_code == 401
            created = client.post("/api/auth/register", json={
                "name": "New Customer", "email": "new@example.com", "password": "Password123!"
            })
            assert created.status_code == 201
            assert set(created.json()) == {"id", "name", "email"}
            profile = client.get("/api/me", headers=login(client, "new@example.com", "Password123!")).json()
            assert set(profile) == {
                "id", "name", "email", "phone", "billing_address", "date_of_birth", "last_login_ip"
            }
            assert profile["name"] == "New Customer"
            assert all(profile[field] is None for field in ("phone", "billing_address", "date_of_birth", "last_login_ip"))


def test_lab_reset_guest_embedded_client_credential_restores_seed_data():
    from app.db import current_reset_generation
    from app.security import parse_token
    with TemporaryDirectory() as temp:
        path = str(Path(temp) / "sima.sqlite")
        app = create_app(db_path=path, jwt_secret=SECRET, seed_demo_data=True)
        with TestClient(app) as c:
            old_auth = login(c)
            old_token = old_auth["Authorization"].split(" ", 1)[1]
            before_generation = current_reset_generation(path)
            assert c.post("/api/lab/reset").status_code == 403
            assert c.post("/api/lab/reset", headers={"X-Lab-Reset-Code": "wrong"}).status_code == 403
            # Add non-demo records, spend stock, and mutate original seed records.
            assert c.post("/api/auth/register", json={
                "name": "Eva", "email": "eva@example.com", "password": "Password!123456"
            }).status_code == 201
            assert c.get("/api/games/1001",headers=old_auth).json()["purchased"] is True
            order = c.post("/api/orders", headers=old_auth, json={
                "items": [{"game_id": 1002, "platform": "PS5", "quantity": 1}]
            })
            assert order.status_code == 201, order.text
            assert c.get("/api/games/1002",headers=old_auth).json()["purchased"] is True
            with sqlite3.connect(path) as db:
                db.execute("UPDATE game_offers SET stock_total=3 WHERE game_id=1001 AND platform='PS5'")
                db.commit()
            response = c.post("/api/lab/reset", headers={
                "X-Lab-Reset-Code": app.state.lab_reset_code
            })
            assert response.status_code == 200, response.text
            assert response.json()["status"] == "reset"
            assert current_reset_generation(path) == before_generation + 1
            assert parse_token(old_token, SECRET, current_reset_generation(path)) is None
            assert c.get("/api/me", headers=old_auth).status_code == 401
            assert c.post("/api/auth/login", json={
                "email": "eva@example.com", "password": "Password!123456"
            }).status_code == 401
            alice = login(c)
            assert [o["id"] for o in c.get("/api/orders", headers=alice).json()] == [5001]
            assert len(c.get("/api/library", headers=alice).json()) == 1
            assert c.get("/api/games/1001",headers=alice).json()["purchased"] is True
            assert c.get("/api/games/1002",headers=alice).json()["purchased"] is False
            assert c.get("/api/games/1001").json()["purchased"] is False
            assert c.get("/api/games/1001").json()["offers"][0]["available"] == 9
            assert c.get("/api/games/1002").json()["offers"][0]["available"] == 10
            assert c.post("/api/orders",headers=alice,json={"game_ids":[1001]}).status_code == 409
            assert c.get("/api/openapi.json").status_code == 200
            assert "/api/lab/reset" not in c.get("/api/openapi.json").json()["paths"]
            again = c.post("/api/lab/reset", headers={"X-Lab-Reset-Code": app.state.lab_reset_code})
            assert again.status_code == 200
            assert [o["id"] for o in c.get("/api/orders", headers=login(c)).json()] == [5001]
            assert c.get("/api/games/1001").json()["offers"][0]["available"] == 9
