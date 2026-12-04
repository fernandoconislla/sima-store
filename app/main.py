"""SIMA Store API: eight commercial operations plus an integrated license validator."""

import os
import hmac
import secrets
import logging
import sqlite3
from contextlib import asynccontextmanager, closing
from datetime import datetime, timezone
from pathlib import Path
from typing import Annotated

from fastapi import Depends, FastAPI, Header, Path as ApiPath, Query, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.exception_handlers import request_validation_exception_handler
from fastapi.responses import JSONResponse, RedirectResponse
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from fastapi.staticfiles import StaticFiles

from .db import connect, current_reset_generation, initialize_database, reset_lab_data, transaction
from .demo_examples import (ALICE_CATALOG_EXAMPLE, ALICE_GAME_DETAIL_EXAMPLE,
                            ALICE_LIBRARY_EXAMPLE, ALICE_LOGIN_EXAMPLE,
                            ALICE_NEW_ORDER_EXAMPLE, ALICE_ORDERS_EXAMPLE,
                            ALICE_PROFILE_EXAMPLE)
from .license_validator import ServiceError, create_license_validator_router
from .models import (CreateOrderRequest, Error, Game, GameDetail, LibraryItem,
                     LoginRequest, Order, RegisterRequest, Token, User, UserProfile)
from .security import check_password, hash_password, make_license_key, make_token, parse_token

IMAGES_PATH = Path(__file__).resolve().parent.parent / "public" / "images"
BRAND_PATH = Path(__file__).resolve().parent.parent / "public" / "brand"
LAB_JWT_SECRET = "SIMA_STORE_SECRET"  # Public fixed signing key: educational lab only.
BEARER = HTTPBearer(auto_error=False, bearerFormat="JWT")
ERRORS = {400: {"model": Error}, 401: {"model": Error}, 404: {"model": Error}, 409: {"model": Error}}


class StoreError(Exception):
    def __init__(self, code: int, error: str, message: str):
        self.code, self.error, self.message = code, error, message


def fail(code: int, error: str, message: str):
    raise StoreError(code, error, message)


def card(row: sqlite3.Row) -> dict:
    return dict(id=row["id"], title=row["title"], price=row["price_cents"]/100,
                currency="USD", image=row["image"])


def read_order(db: sqlite3.Connection, order_id: int) -> dict:
    order = db.execute("SELECT id,total_cents,created_at FROM orders WHERE id=?", (order_id,)).fetchone()
    rows = db.execute("SELECT game_id,title,price_cents,platform FROM order_items WHERE order_id=? ORDER BY id",
                      (order_id,)).fetchall()
    return dict(id=order["id"], total=order["total_cents"]/100, currency="USD",
                created_at=order["created_at"],
                items=[dict(game_id=x["game_id"],title=x["title"],price=x["price_cents"]/100,
                            platform=x["platform"]) for x in rows])


def create_app(*, db_path: str | None = None, jwt_secret: str | None = None,
               seed_demo_data: bool | None = None) -> FastAPI:
    db_file = db_path or os.environ.get("SQLITE_PATH", "./data/sima.sqlite")
    secret = jwt_secret if jwt_secret is not None else LAB_JWT_SECRET
    seed = seed_demo_data if seed_demo_data is not None else os.environ.get("SEED_DEMO_DATA", "true").lower() != "false"
    reset_code = os.environ.get("SIMA_LAB_RESET_CODE") or secrets.token_urlsafe(24)
    if len(reset_code) < 16:
        raise RuntimeError("SIMA_LAB_RESET_CODE must have at least 16 characters")

    @asynccontextmanager
    async def lifespan(_app: FastAPI):
        if len(secret) < 16 or secret.startswith("REPLACE_WITH_"):
            raise RuntimeError("JWT signing key must be at least 16 characters long")
        initialize_database(db_file, seed_demo_data=seed)
        logging.getLogger('sima.lab').warning('SIMA Lab reset code (keep private): %s', reset_code)
        yield

    app = FastAPI(
        title="SIMA Store API", version="0.2.0",
        description="SIMA Store demo backend: five games, Alice and Bob, and fictional purchases. For educational use only.",
        docs_url="/api/docs", redoc_url=None, openapi_url="/api/openapi.json",
        lifespan=lifespan,
        openapi_tags=[
            {"name": "Authentication", "description": "Register and sign in"},
            {"name": "Account", "description": "Authenticated account profile"},
            {"name": "Games", "description": "Game catalog, search and details"},
            {"name": "Orders", "description": "Demo checkout and order history"},
            {"name": "Library", "description": "Owned games and demo activation keys"},
            {"name": "License Validator", "description": "Validate fictional game keys with the independent X-API-Key credential"},
        ],
    )
    app.openapi_version = "3.0.3"
    app.state.lab_reset_code = reset_code  # For isolated tests and deployments.

    @app.exception_handler(StoreError)
    async def store_error(_request: Request, exc: StoreError):
        return JSONResponse(status_code=exc.code, content={"error": exc.error, "message": exc.message})

    @app.exception_handler(RequestValidationError)
    async def validation_error(_request: Request, _exc: RequestValidationError):
        # Preserve the validator's original 422 response while store endpoints use 400.
        if _request.url.path == "/license-validator/api/licenses/validate":
            return await request_validation_exception_handler(_request, _exc)
        return JSONResponse(status_code=400,
                            content={"error": "VALIDATION_ERROR", "message": "Invalid request data"})

    @app.exception_handler(ServiceError)
    async def service_error(_request: Request, exc: ServiceError):
        return JSONResponse(status_code=exc.status_code,
                            content={"error": exc.error, "message": exc.message})

    def get_user(credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(BEARER)]) -> sqlite3.Row:
        if not credentials or credentials.scheme.lower() != "bearer":
            fail(401, "UNAUTHORIZED", "Sign in to continue")
        user_id = parse_token(credentials.credentials, secret,
                              expected_generation=current_reset_generation(db_file))
        if user_id is None:
            fail(401, "UNAUTHORIZED", "Sign in to continue")
        with closing(connect(db_file)) as db:
            row = db.execute("""SELECT id,name,email,phone,billing_address,date_of_birth,
                                last_login_ip FROM users WHERE id=?""", (user_id,)).fetchone()
        if not row:
            fail(401, "UNAUTHORIZED", "User not found")
        return row

    def optional_user(
        request: Request,
        credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(BEARER)],
    ) -> sqlite3.Row | None:
        # Browsing the store is public; any supplied Authorization must be valid.
        if "authorization" not in request.headers:
            return None
        return get_user(credentials)

    app.mount("/images", StaticFiles(directory=IMAGES_PATH), name="images")
    app.mount("/brand", StaticFiles(directory=BRAND_PATH, html=True), name="brand")


    # Administrative lab control only: no customer JWT required, so Guest can reset.
    # A random, server-side code is printed to Docker logs at startup.
    # Keep this out of public Swagger's nine commercial/API operations.
    @app.post("/api/lab/reset", include_in_schema=False)
    def reset_lab(x_lab_reset_code: Annotated[str | None, Header()] = None):
        if not x_lab_reset_code or not hmac.compare_digest(
                x_lab_reset_code, reset_code):
            fail(403, "LAB_RESET_FORBIDDEN", "Invalid lab reset code")
        try:
            reset_lab_data(db_file)
        except Exception:
            logging.getLogger("sima.lab").exception("Lab reset failed")
            fail(500, "LAB_RESET_FAILED", "Could not restore demo data")
        return {"status": "reset", "message": "Demo lab data restored"}

    @app.post("/api/auth/register", response_model=User, status_code=201,
              tags=["Authentication"], summary="Register account",
              description="Create a customer account. Roles and additional fields are not accepted.",
              responses={400: ERRORS[400],409: ERRORS[409]})
    def register(data: RegisterRequest):
        name = data.name.strip()
        if len(name) < 2:
            fail(400, "VALIDATION_ERROR", "Invalid request data")
        email = str(data.email).strip().lower()
        with transaction(db_file) as db:
            try:
                cursor = db.execute("INSERT INTO users (name,email,password_hash,created_at) VALUES (?,?,?,?)",
                        (name, email, hash_password(data.password), datetime.now(timezone.utc).isoformat().replace("+00:00","Z")))
            except sqlite3.IntegrityError:
                fail(409, "EMAIL_IN_USE", "An account with this email already exists")
        return dict(id=cursor.lastrowid, name=name, email=email)

    @app.post("/api/auth/login", response_model=Token,
              tags=["Authentication"], summary="Sign in",
              description="Returns a JWT valid for 24 hours. Demo users: alice@sima-store.test and bob@sima-store.test.",
              responses={400: ERRORS[400],401: ERRORS[401]},
              openapi_extra={"requestBody": {"content": {"application/json": {
                  "example": ALICE_LOGIN_EXAMPLE}}}})
    def login(data: LoginRequest):
        with closing(connect(db_file)) as db:
            user = db.execute("SELECT id,email,password_hash FROM users WHERE email=?",
                              (str(data.email).strip().lower(),)).fetchone()
        if not user or not check_password(data.password, user["password_hash"]):
            fail(401, "INVALID_CREDENTIALS", "Invalid email or password")
        return dict(token=make_token(user["id"],user["email"],secret,
                           generation=current_reset_generation(db_file)),token_type="Bearer",expires_in=86400)

    @app.get("/api/me", response_model=UserProfile, tags=["Account"], summary="View profile",
             responses={401: ERRORS[401]},
             openapi_extra={"responses": {"200": {"content": {"application/json": {
                 "example": ALICE_PROFILE_EXAMPLE}}}}})
    def me(user: Annotated[sqlite3.Row, Depends(get_user)]):
        return dict(user)

    @app.get("/api/games", response_model=list[Game], tags=["Games"],
             summary="List or search games", responses={400: ERRORS[400], 401: ERRORS[401]},
             description="Public catalog. A supplied Bearer JWT must be valid; no sign-in is required when no token is sent. Optional search by title only.",
             openapi_extra={"security": [{}],
                            "responses": {"200": {"content": {"application/json": {
                                "example": ALICE_CATALOG_EXAMPLE}}}}})
    def list_games(user: Annotated[sqlite3.Row | None, Depends(optional_user)],
                   q: Annotated[str | None, Query(min_length=1, max_length=80, description="Search by game title", examples=["Grand"])] = None):
        with closing(connect(db_file)) as db:
            if q is None:
                rows = db.execute("SELECT * FROM games WHERE active=1 ORDER BY id").fetchall()
            else:
                escaped = q.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
                rows = db.execute("SELECT * FROM games WHERE active=1 AND title LIKE ? ESCAPE '\\' COLLATE NOCASE ORDER BY id",
                                  (f"%{escaped}%",)).fetchall()
        return [card(r) for r in rows]

    @app.get("/api/games/{id}", response_model=GameDetail, tags=["Games"],
             summary="Game details", responses={400: ERRORS[400],404: ERRORS[404],401: ERRORS[401]},
             description="Public game details. A supplied Bearer JWT must be valid; no sign-in is required when no token is sent.",
             openapi_extra={"security": [{}],
                            "responses": {"200": {"content": {"application/json": {
                                "example": ALICE_GAME_DETAIL_EXAMPLE}}}}})
    def game_detail(id: Annotated[int, ApiPath(ge=1, examples=[1001])],
                    user: Annotated[sqlite3.Row | None, Depends(optional_user)]):
        with closing(connect(db_file)) as db:
            row = db.execute("SELECT * FROM games WHERE id=? AND active=1",(id,)).fetchone()
            if not row:
                fail(404, "GAME_NOT_FOUND", "Game not found")
            offers = db.execute("""
                SELECT ofr.platform,ofr.price_cents,ofr.stock_total-COUNT(oi.id) AS available
                FROM game_offers ofr
                LEFT JOIN order_items oi ON oi.game_id=ofr.game_id
                                        AND oi.platform=ofr.platform
                WHERE ofr.game_id=?
                GROUP BY ofr.game_id,ofr.platform
                ORDER BY CASE WHEN ofr.platform='PS5' THEN 0
                              WHEN ofr.platform='Xbox Series X|S' THEN 1 ELSE 2 END
            """, (id,)).fetchall()
        return {**card(row), "description": row["description"], "platform": row["platform"],
                "offers": [dict(platform=x["platform"], price=x["price_cents"]/100,
                                currency="USD", available=max(0,x["available"])) for x in offers]}

    @app.post("/api/orders", response_model=Order, status_code=201,
              tags=["Orders"], summary="Place demo order",
              description="Reseller checkout: repeat game_ids to purchase multiple PS5 keys (legacy clients), or use items with game_id, platform and quantity to purchase up to 20 licenses. Every unit has a unique activation key. Stock is checked atomically for each game/platform; previously purchased titles can be bought again.",
              responses=ERRORS,
              openapi_extra={"requestBody": {"content": {"application/json": {
                  "example": ALICE_NEW_ORDER_EXAMPLE}}}})
    def create_order(data: CreateOrderRequest, user: Annotated[sqlite3.Row, Depends(get_user)]):
        user_id = user["id"]
        if data.game_ids is not None:
            lines = [(gid, "PS5", 1) for gid in data.game_ids]
        else:
            lines = [(line.game_id, line.platform, line.quantity) for line in data.items]
        demand = {}
        for game_id, platform, quantity in lines:
            key = (game_id, platform)
            demand[key] = demand.get(key, 0) + quantity
        with transaction(db_file) as db:
            offers = {}
            for (game_id, platform), quantity in demand.items():
                game = db.execute(
                    "SELECT id,title,active FROM games WHERE id=?", (game_id,)
                ).fetchone()
                if not game or not game["active"]:
                    fail(404, "GAME_NOT_FOUND", f"Game not found: {game_id}")
                offer = db.execute(
                    "SELECT price_cents,stock_total FROM game_offers "
                    "WHERE game_id=? AND platform=?", (game_id, platform)
                ).fetchone()
                if not offer:
                    fail(404, "PLATFORM_NOT_AVAILABLE",
                         f"Game {game_id} is not offered for {platform}")
                issued = db.execute(
                    "SELECT COUNT(*) FROM order_items WHERE game_id=? AND platform=?",
                    (game_id, platform)
                ).fetchone()[0]
                if issued + quantity > offer["stock_total"]:
                    fail(409, "INSUFFICIENT_LICENSE_STOCK",
                         f"Only {max(0,offer['stock_total']-issued)} licenses left "
                         f"for game {game_id} on {platform}")
                offers[(game_id, platform)] = (game["title"], offer["price_cents"])
            total = sum(offers[key][1] * quantity for key, quantity in demand.items())
            cursor = db.execute(
                "INSERT INTO orders (user_id,total_cents,created_at) VALUES (?,?,?)",
                (user_id,total,datetime.now(timezone.utc).isoformat().replace("+00:00","Z"))
            )
            order_id = cursor.lastrowid
            for game_id, platform, quantity in lines:
                title, price = offers[(game_id,platform)]
                for _ in range(quantity):
                    db.execute(
                        "INSERT INTO order_items "
                        "(order_id,game_id,platform,title,price_cents,license_key) "
                        "VALUES (?,?,?,?,?,?)",
                        (order_id,game_id,platform,title,price,make_license_key())
                    )
            result = read_order(db, order_id)
        return result

    @app.get("/api/orders", response_model=list[Order], tags=["Orders"],
             summary="Order history", responses={401: ERRORS[401]},
             description="Alice: order 5001; Bob: order 5003. Each initial order contains one game. Activation keys are not included. The example shows Alice's records on a fresh demo database.",
             openapi_extra={"responses": {"200": {"content": {"application/json": {
                 "example": ALICE_ORDERS_EXAMPLE}}}}})
    def orders(user: Annotated[sqlite3.Row, Depends(get_user)]):
        with closing(connect(db_file)) as db:
            rows = db.execute("SELECT id FROM orders WHERE user_id=? ORDER BY id DESC",(user["id"],)).fetchall()
            return [read_order(db,row["id"]) for row in rows]

    @app.get("/api/library", response_model=list[LibraryItem], tags=["Library"],
             summary="Owned games and activation keys", responses={401: ERRORS[401]},
             description="Returns one entry per issued activation key, including duplicate game IDs purchased in separate quantities and their actual platforms.",
             openapi_extra={"responses": {"200": {"content": {"application/json": {
                 "example": ALICE_LIBRARY_EXAMPLE}}}}})
    def library(user: Annotated[sqlite3.Row, Depends(get_user)]):
        with closing(connect(db_file)) as db:
            rows = db.execute("""SELECT oi.game_id,oi.title,oi.platform,g.image,oi.license_key,
                o.id AS order_id,o.created_at AS purchased_at FROM order_items oi
                JOIN orders o ON o.id=oi.order_id JOIN games g ON g.id=oi.game_id
                WHERE o.user_id=? ORDER BY o.id DESC,oi.id""",(user["id"],)).fetchall()
        return [dict(r) for r in rows]

    # One OpenAPI document lists all nine endpoints, with separate auth schemes.
    app.include_router(create_license_validator_router(db_path=db_file))

    # Existing validator Swagger bookmarks now point to the unified documentation.
    @app.get("/license-validator/api/docs", include_in_schema=False)
    def old_validator_docs():
        return RedirectResponse(url="/api/docs", status_code=307)

    @app.get("/license-validator/api/openapi.json", include_in_schema=False)
    def old_validator_openapi():
        return RedirectResponse(url="/api/openapi.json", status_code=307)

    return app


app = create_app()
