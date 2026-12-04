"""Backend mínimo de SIMA Store, Python/FastAPI: ocho operaciones comerciales."""

import os
import sqlite3
from contextlib import asynccontextmanager, closing
from datetime import datetime, timezone
from pathlib import Path
from typing import Annotated

from fastapi import Depends, FastAPI, Path as ApiPath, Query, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from fastapi.staticfiles import StaticFiles

from .db import connect, initialize_database, transaction
from .models import (CreateOrderRequest, Error, Game, GameDetail, LibraryItem,
                     LoginRequest, Order, RegisterRequest, Token, User)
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
                currency="PEN", image=row["image"])


def read_order(db: sqlite3.Connection, order_id: int) -> dict:
    order = db.execute("SELECT id,total_cents,created_at FROM orders WHERE id=?", (order_id,)).fetchone()
    rows = db.execute("SELECT game_id,title,price_cents FROM order_items WHERE order_id=? ORDER BY id",
                      (order_id,)).fetchall()
    return dict(id=order["id"], total=order["total_cents"]/100, currency="PEN",
                created_at=order["created_at"],
                items=[dict(game_id=x["game_id"],title=x["title"],price=x["price_cents"]/100) for x in rows])


def create_app(*, db_path: str | None = None, jwt_secret: str | None = None,
               seed_demo_data: bool | None = None) -> FastAPI:
    db_file = db_path or os.environ.get("SQLITE_PATH", "./data/sima.sqlite")
    secret = jwt_secret if jwt_secret is not None else LAB_JWT_SECRET
    seed = seed_demo_data if seed_demo_data is not None else os.environ.get("SEED_DEMO_DATA", "true").lower() != "false"

    @asynccontextmanager
    async def lifespan(_app: FastAPI):
        if len(secret) < 16 or secret.startswith("REPLACE_WITH_"):
            raise RuntimeError("La clave JWT debe tener al menos 16 caracteres")
        initialize_database(db_file, seed_demo_data=seed)
        yield

    app = FastAPI(
        title="SIMA Store API", version="0.2.0",
        description="Backend Python de SIMA Store. MVP funcional: 5 juegos, Alice y Bob con 2 pedidos cada uno. Sin vulnerabilidades intencionales.",
        docs_url="/api/docs", redoc_url=None, openapi_url="/api/openapi.json",
        lifespan=lifespan,
        openapi_tags=[
            {"name": "Autenticación", "description": "Registro e inicio de sesión"},
            {"name": "Usuario", "description": "Perfil autenticado"},
            {"name": "Catálogo", "description": "Listado, búsqueda y detalle"},
            {"name": "Compras", "description": "Compra ficticia e historial"},
            {"name": "Biblioteca", "description": "Claves digitales adquiridas"},
        ],
    )
    app.openapi_version = "3.0.3"

    @app.exception_handler(StoreError)
    async def store_error(_request: Request, exc: StoreError):
        return JSONResponse(status_code=exc.code, content={"error": exc.error, "message": exc.message})

    @app.exception_handler(RequestValidationError)
    async def validation_error(_request: Request, _exc: RequestValidationError):
        return JSONResponse(status_code=400,
                            content={"error": "VALIDATION_ERROR", "message": "Los datos de la solicitud no son válidos"})

    def get_user(credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(BEARER)]) -> sqlite3.Row:
        if not credentials or credentials.scheme.lower() != "bearer":
            fail(401, "UNAUTHORIZED", "Inicia sesión para continuar")
        user_id = parse_token(credentials.credentials, secret)
        if user_id is None:
            fail(401, "UNAUTHORIZED", "Inicia sesión para continuar")
        with closing(connect(db_file)) as db:
            row = db.execute("SELECT id,name,email FROM users WHERE id=?", (user_id,)).fetchone()
        if not row:
            fail(401, "UNAUTHORIZED", "Usuario inexistente")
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

    @app.post("/api/auth/register", response_model=User, status_code=201,
              tags=["Autenticación"], summary="Registrar cliente",
              description="Crea una cuenta. No acepta roles ni propiedades adicionales.",
              responses={400: ERRORS[400],409: ERRORS[409]})
    def register(data: RegisterRequest):
        name = data.name.strip()
        if len(name) < 2:
            fail(400, "VALIDATION_ERROR", "Los datos de la solicitud no son válidos")
        email = str(data.email).strip().lower()
        with transaction(db_file) as db:
            try:
                cursor = db.execute("INSERT INTO users (name,email,password_hash,created_at) VALUES (?,?,?,?)",
                        (name, email, hash_password(data.password), datetime.now(timezone.utc).isoformat().replace("+00:00","Z")))
            except sqlite3.IntegrityError:
                fail(409, "EMAIL_IN_USE", "Ya existe una cuenta con ese correo")
        return dict(id=cursor.lastrowid, name=name, email=email)

    @app.post("/api/auth/login", response_model=Token,
              tags=["Autenticación"], summary="Iniciar sesión",
              description="Devuelve un JWT de 24 horas. Usuarios demo: alice@sima-store.test y bob@sima-store.test.",
              responses={400: ERRORS[400],401: ERRORS[401]})
    def login(data: LoginRequest):
        with closing(connect(db_file)) as db:
            user = db.execute("SELECT id,email,password_hash FROM users WHERE email=?",
                              (str(data.email).strip().lower(),)).fetchone()
        if not user or not check_password(data.password, user["password_hash"]):
            fail(401, "INVALID_CREDENTIALS", "Correo o contraseña incorrectos")
        return dict(token=make_token(user["id"],user["email"],secret),token_type="Bearer",expires_in=86400)

    @app.get("/api/me", response_model=User, tags=["Usuario"], summary="Ver perfil",
             responses={401: ERRORS[401]})
    def me(user: Annotated[sqlite3.Row, Depends(get_user)]):
        return dict(user)

    @app.get("/api/games", response_model=list[Game], tags=["Catálogo"],
             summary="Listar o buscar videojuegos", responses={400: ERRORS[400], 401: ERRORS[401]},
             description="Catálogo público. Si se envía Authorization, el JWT debe ser válido; sin token no exige login. Solo búsqueda opcional por nombre; sin filtros ni ordenación.",
             openapi_extra={"security": [{}]})
    def list_games(user: Annotated[sqlite3.Row | None, Depends(optional_user)],
                   q: Annotated[str | None, Query(min_length=1, max_length=80, description="Texto en el título del videojuego")] = None):
        with closing(connect(db_file)) as db:
            if q is None:
                rows = db.execute("SELECT * FROM games WHERE active=1 ORDER BY id").fetchall()
            else:
                escaped = q.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
                rows = db.execute("SELECT * FROM games WHERE active=1 AND title LIKE ? ESCAPE '\\' COLLATE NOCASE ORDER BY id",
                                  (f"%{escaped}%",)).fetchall()
        return [card(r) for r in rows]

    @app.get("/api/games/{id}", response_model=GameDetail, tags=["Catálogo"],
             summary="Detalle de videojuego", responses={400: ERRORS[400],404: ERRORS[404],401: ERRORS[401]},
             description="Detalle público. Si se envía Authorization, el JWT debe ser válido; sin token no exige login.",
             openapi_extra={"security": [{}]})
    def game_detail(id: Annotated[int, ApiPath(ge=1, examples=[1001])],
                    user: Annotated[sqlite3.Row | None, Depends(optional_user)]):
        with closing(connect(db_file)) as db:
            row = db.execute("SELECT * FROM games WHERE id=? AND active=1",(id,)).fetchone()
        if not row:
            fail(404, "GAME_NOT_FOUND", "Videojuego no encontrado")
        return {**card(row), "description": row["description"], "platform": row["platform"]}

    @app.post("/api/orders", response_model=Order, status_code=201,
              tags=["Compras"], summary="Confirmar compra ficticia",
              description="El backend calcula precios desde SQLite y entrega claves ficticias. No se admiten compras duplicadas por usuario.",
              responses=ERRORS)
    def create_order(data: CreateOrderRequest, user: Annotated[sqlite3.Row, Depends(get_user)]):
        user_id = user["id"]
        with transaction(db_file) as db:
            games = []
            for game_id in data.game_ids:
                g = db.execute("SELECT * FROM games WHERE id=? AND active=1", (game_id,)).fetchone()
                if not g:
                    fail(404, "GAME_NOT_FOUND", f"No existe el videojuego {game_id}")
                owns = db.execute("""SELECT 1 FROM order_items oi JOIN orders o ON o.id=oi.order_id
                    WHERE o.user_id=? AND oi.game_id=? LIMIT 1""", (user_id,game_id)).fetchone()
                if owns:
                    fail(409,"GAME_ALREADY_OWNED",f"Ya adquiriste el videojuego {game_id}")
                games.append(g)
            total = sum(g["price_cents"] for g in games)
            cursor = db.execute("INSERT INTO orders (user_id,total_cents,created_at) VALUES (?,?,?)",
                                (user_id,total,datetime.now(timezone.utc).isoformat().replace("+00:00","Z")))
            order_id = cursor.lastrowid
            for g in games:
                db.execute("INSERT INTO order_items (order_id,game_id,title,price_cents,license_key) VALUES (?,?,?,?,?)",
                           (order_id,g["id"],g["title"],g["price_cents"],make_license_key()))
            result = read_order(db, order_id)
        return result

    @app.get("/api/orders", response_model=list[Order], tags=["Compras"],
             summary="Historial de compras", responses={401: ERRORS[401]},
             description="Alice: 5001/5002, Bob: 5003/5004. No incluye claves de activación.")
    def orders(user: Annotated[sqlite3.Row, Depends(get_user)]):
        with closing(connect(db_file)) as db:
            rows = db.execute("SELECT id FROM orders WHERE user_id=? ORDER BY id DESC",(user["id"],)).fetchall()
            return [read_order(db,row["id"]) for row in rows]

    @app.get("/api/library", response_model=list[LibraryItem], tags=["Biblioteca"],
             summary="Biblioteca y claves digitales", responses={401: ERRORS[401]},
             description="Solo muestra las claves ficticias adquiridas por el usuario autenticado.")
    def library(user: Annotated[sqlite3.Row, Depends(get_user)]):
        with closing(connect(db_file)) as db:
            rows = db.execute("""SELECT oi.game_id,oi.title,g.platform,g.image,oi.license_key,
                o.id AS order_id,o.created_at AS purchased_at FROM order_items oi
                JOIN orders o ON o.id=oi.order_id JOIN games g ON g.id=oi.game_id
                WHERE o.user_id=? ORDER BY o.id DESC,oi.id""",(user["id"],)).fetchall()
        return [dict(r) for r in rows]

    return app


app = create_app()
