"""Twenty-title digital catalog, image delivery, ownership and reset contract."""
import sqlite3
from pathlib import Path
from tempfile import TemporaryDirectory
from xml.etree import ElementTree

from fastapi.testclient import TestClient

from app.demo_data import DEMO_PASSWORD, GAMES, GAME_OFFERS
from app.main import create_app

SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef"


def login(client, email):
    response = client.post("/api/auth/login", json={
        "email": email, "password": DEMO_PASSWORD
    })
    assert response.status_code == 200
    return {"Authorization": "Bearer " + response.json()["token"]}


def test_all_twenty_products_have_unique_covers_and_valid_platform_offers():
    assert len(GAMES) == 20
    assert [g[0] for g in GAMES] == list(range(1001, 1021))
    assert len({g[1].casefold() for g in GAMES}) == 20
    assert len({g[5] for g in GAMES}) == 20
    assert all(g[4] > 0 and g[3] == "PS5" for g in GAMES)
    assert all(len(g[2]) > 50 for g in GAMES)
    offer_map = {(id, platform): (price, stock) for id, platform, price, stock in GAME_OFFERS}
    assert len(offer_map) == len(GAME_OFFERS)
    assert all(g[0] in {id for id, _ in offer_map} for g in GAMES)
    assert all(stock == 10 and price > 0 for price, stock in offer_map.values())

    with TemporaryDirectory() as folder:
        db_file = str(Path(folder) / "data.sqlite")
        with TestClient(create_app(db_path=db_file, jwt_secret=SECRET, seed_demo_data=True)) as client:
            assert len(client.get("/api/games").json()) == 20
            alice = login(client, "alice@sima-store.test")
            bob = login(client, "bob@sima-store.test")
            assert {g["id"] for g in client.get("/api/games", headers=alice).json() if g["purchased"]} == {1001}
            assert {g["id"] for g in client.get("/api/games", headers=bob).json() if g["purchased"]} == {1004}
            for gid, title, description, platform, cents, image in GAMES:
                detail = client.get(f"/api/games/{gid}")
                signed = client.get(f"/api/games/{gid}", headers=alice)
                assert detail.status_code == signed.status_code == 200
                assert detail.json()["title"] == title
                assert detail.json()["description"] == description
                assert detail.json()["platform"] == platform
                assert detail.json()["price"] == cents / 100
                assert detail.json()["purchased"] is False
                assert signed.json()["purchased"] == (gid == 1001)
                offers = {o["platform"]: o for o in detail.json()["offers"]}
                assert set(offers) == {p for id, p, _, _ in GAME_OFFERS if id == gid}
                for p, offer in offers.items():
                    assert offer["available"] == offer_map[(gid,p)][1] - int(
                        gid in (1001, 1004) and p == "PS5")
                cover = client.get(image)
                assert cover.status_code == 200, image
                assert "svg" in cover.headers["content-type"]
                assert ElementTree.fromstring(cover.content).tag.endswith("svg")
                assert "DEMO COVER" in cover.text
            assert [g["id"] for g in client.get("/api/games?q=Silksong").json()] == [1018]
            assert [g["id"] for g in client.get("/api/games?q=SHADOWS").json()] == [1007]
            assert client.get("/api/games?q=%25").json() == []


def test_new_title_purchase_ownership_validator_and_reset_baseline():
    from app.license_validator import LAB_LICENSE_SERVICE_API_KEY
    with TemporaryDirectory() as folder:
        db_file = str(Path(folder) / "store.sqlite")
        app = create_app(db_path=db_file, jwt_secret=SECRET, seed_demo_data=True)
        with TestClient(app) as client:
            alice = login(client, "alice@sima-store.test")
            purchase = client.post("/api/orders", headers=alice, json={"game_ids":[1020]})
            assert purchase.status_code == 201, purchase.text
            assert purchase.json()["total"] == 59.90
            assert client.get("/api/games/1020",headers=alice).json()["purchased"] is True
            assert client.get("/api/games/1020").json()["purchased"] is False
            assert client.post("/api/orders",headers=alice,json={"game_ids":[1020]}).status_code == 409
            assert client.get("/api/games/1020").json()["offers"][0]["available"] == 9
            license_item = next(
                x for x in client.get("/api/library",headers=alice).json()
                if x["game_id"] == 1020
            )
            verified = client.post("/license-validator/api/licenses/validate",
                json={"game_id":1020,"license_key":license_item["license_key"]},
                headers={"X-API-Key":LAB_LICENSE_SERVICE_API_KEY})
            assert verified.status_code == 200 and verified.json()["valid"] is True
            reset = client.post("/api/lab/reset",
                headers={"X-Lab-Reset-Code":app.state.lab_reset_code})
            assert reset.status_code == 200
            assert len(client.get("/api/games").json()) == 20
            fresh = login(client, "alice@sima-store.test")
            assert {g["id"] for g in client.get("/api/games", headers=fresh).json() if g["purchased"]} == {1001}
            assert client.get("/api/games/1020").json()["offers"][0]["available"] == 10
            assert client.get("/api/games/1020",headers=fresh).json()["purchased"] is False
            assert [o["id"] for o in client.get("/api/orders",headers=fresh).json()] == [5001]
            with sqlite3.connect(db_file) as db:
                assert db.execute("SELECT COUNT(*) FROM games WHERE active=1").fetchone()[0] == 20
                assert db.execute("SELECT COUNT(*) FROM game_offers").fetchone()[0] == len(GAME_OFFERS)
                assert db.execute("SELECT COUNT(*) FROM order_items").fetchone()[0] == 2
