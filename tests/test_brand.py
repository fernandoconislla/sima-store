"""Regression tests for the published brand identity assets."""
from pathlib import Path
import json
import re
from fastapi.testclient import TestClient
from backend.main import create_app

BASE = Path(__file__).resolve().parent.parent / "public" / "brand"
PALETTE = {"#10131B", "#2672E8", "#FFFFFF", "#886AFF"}
SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

def test_brand_tokens_and_svgs():
    tokens = json.loads((BASE / "tokens.json").read_text(encoding="utf-8"))
    assert set(tokens["brandColors"].values()) == PALETTE
    for name in ("icon.svg", "controller-v2.svg", "controller-white-v2.svg", "logo-dark.svg", "logo-light.svg", "home-android.svg", "board.svg"):
        svg = (BASE / name).read_text(encoding="utf-8")
        assert svg.startswith("<svg ")
        assert "<image" not in svg and "data:image" not in svg
        assert set(re.findall(r"#[0-9A-Fa-f]{6}\b", svg)) <= PALETTE
    # One-tint symbol with transparent cut-outs, same form on Android.
    blue_master = (BASE / "controller-v2.svg").read_text(encoding="utf-8")
    white_master = (BASE / "controller-white-v2.svg").read_text(encoding="utf-8")
    android_icon = (BASE / "icon.svg").read_text(encoding="utf-8")
    assert set(re.findall(r"#[0-9A-Fa-f]{6}\b", blue_master)) == {"#2672E8"}
    assert set(re.findall(r"#[0-9A-Fa-f]{6}\b", white_master)) == {"#FFFFFF"}
    assert set(re.findall(r"#[0-9A-Fa-f]{6}\b", android_icon)) == {"#2672E8", "#10131B"}
    assert 'fill-rule="evenodd"' in blue_master and 'fill-rule="evenodd"' in android_icon
    drawable = (BASE.parent.parent / "design" / "android" / "res" / "drawable" / "ic_sima_controller.xml").read_text(encoding="utf-8")
    assert 'android:fillType="evenOdd"' in drawable and "#2672E8" in drawable
    assert (BASE / "index.html").is_file()

def test_brand_static_route_and_no_extra_business_endpoints(tmp_path):
    app = create_app(db_path=str(tmp_path / "db.sqlite"), jwt_secret=SECRET, seed_demo_data=False)
    with TestClient(app) as client:
        page = client.get("/brand/")
        assert page.status_code == 200 and "Visual identity" in page.text
        assert '<html lang="en">' in page.text
        assert "Premium gaming." in page.text
        mockup = client.get("/brand/home-android.svg")
        assert mockup.status_code == 200
        assert "Search games..." in mockup.text
        assert "$79.90" in mockup.text and "S/ " not in mockup.text
        assert "GRAND THEFT AUTO VI" in mockup.text
        assert client.get("/brand/board.svg").status_code == 200
        assert client.get("/brand/logo-dark.svg").status_code == 200
        assert client.get("/brand/tokens.json").json()["brandColors"]["blue"] == "#2672E8"
        paths = client.get("/api/openapi.json").json()["paths"]
        assert sum(method in ("get", "post", "put", "patch", "delete")
                   for operations in paths.values() for method in operations) == 9
        assert "/license-validator/api/licenses/validate" in paths
        assert all(not path.startswith("/brand") for path in paths)
