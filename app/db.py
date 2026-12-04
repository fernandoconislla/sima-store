"""Persistencia SQLite estándar, sin ORM ni segundo proceso de base de datos."""
from __future__ import annotations

import sqlite3
from contextlib import contextmanager
from datetime import datetime, timezone
from pathlib import Path
from collections.abc import Iterator
from .demo_data import DEMO_ORDERS, DEMO_PASSWORD, DEMO_USERS, GAMES
from .security import hash_password, check_password

SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    email TEXT NOT NULL COLLATE NOCASE UNIQUE,
    password_hash TEXT NOT NULL,
    created_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS games (
    id INTEGER PRIMARY KEY,
    title TEXT NOT NULL UNIQUE,
    description TEXT NOT NULL,
    platform TEXT NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
    image TEXT NOT NULL,
    active INTEGER NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS orders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL REFERENCES users(id),
    total_cents INTEGER NOT NULL CHECK (total_cents >= 0),
    created_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS order_items (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    order_id INTEGER NOT NULL REFERENCES orders(id),
    game_id INTEGER NOT NULL REFERENCES games(id),
    title TEXT NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
    license_key TEXT NOT NULL UNIQUE,
    UNIQUE (order_id, game_id)
);
CREATE INDEX IF NOT EXISTS idx_orders_user ON orders(user_id);
CREATE INDEX IF NOT EXISTS idx_items_game ON order_items(game_id);
"""


def connect(path: str) -> sqlite3.Connection:
    conn = sqlite3.connect(path, timeout=10.0)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.execute("PRAGMA busy_timeout = 10000")
    return conn


@contextmanager
def transaction(path: str) -> Iterator[sqlite3.Connection]:
    conn = connect(path)
    try:
        conn.execute("BEGIN IMMEDIATE")
        yield conn
        conn.commit()
    except BaseException:
        conn.rollback()
        raise
    finally:
        conn.close()


def initialize_database(path: str, seed_demo_data: bool = True) -> None:
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    conn = connect(path)
    try:
        if path != ":memory:":
            conn.execute("PRAGMA journal_mode = WAL")
        conn.executescript(SCHEMA)
        conn.commit()
    finally:
        conn.close()

    with transaction(path) as db:
        for game in GAMES:
            db.execute("""INSERT OR IGNORE INTO games
                (id,title,description,platform,price_cents,image) VALUES (?,?,?,?,?,?)""", game)
        db.execute("UPDATE games SET active=0 WHERE id=1006 AND title='Iron Circuit'")

    if seed_demo_data:
        seed_demo(path)


def seed_demo(path: str) -> None:
    """Idempotente: conserva compras y contraseñas personalizadas; migra el hash demo antiguo."""
    user_ids = {}
    with transaction(path) as db:
        for preferred_id, name, email in DEMO_USERS:
            row = db.execute("SELECT id,password_hash FROM users WHERE email=?", (email,)).fetchone()
            if row:
                user_ids[email] = row["id"]
                # Migrate only the known original demo credential.
                # Do not overwrite a custom password set by the user.
                if check_password("SimaDemo2026!", row["password_hash"]):
                    db.execute("UPDATE users SET password_hash=? WHERE id=?",
                               (hash_password(DEMO_PASSWORD), row["id"]))
                continue
            desired_id_used = db.execute("SELECT 1 FROM users WHERE id=?", (preferred_id,)).fetchone()
            now = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")
            hashed = hash_password(DEMO_PASSWORD)
            if desired_id_used:
                cursor = db.execute("INSERT INTO users (name,email,password_hash,created_at) VALUES (?,?,?,?)",
                                    (name,email,hashed,now))
            else:
                cursor = db.execute("INSERT INTO users (id,name,email,password_hash,created_at) VALUES (?,?,?,?,?)",
                                    (preferred_id,name,email,hashed,now))
            user_ids[email] = cursor.lastrowid

        for order_id, email, game_ids, created_at in DEMO_ORDERS:
            user_id = user_ids[email]
            existing = db.execute("SELECT user_id FROM orders WHERE id=?", (order_id,)).fetchone()
            if existing:
                if existing["user_id"] != user_id:
                    raise RuntimeError(f"Conflicto con pedido demo {order_id}")
                continue
            rows = []
            for game_id in game_ids:
                game = db.execute("SELECT id,title,price_cents,active FROM games WHERE id=?", (game_id,)).fetchone()
                if not game or not game["active"]:
                    raise RuntimeError(f"Videojuego demo no disponible: {game_id}")
                rows.append(game)
            total = sum(game["price_cents"] for game in rows)
            db.execute("INSERT INTO orders (id,user_id,total_cents,created_at) VALUES (?,?,?,?)",
                       (order_id,user_id,total,created_at))
            for game in rows:
                license_key = f"SIMA-{user_id:08X}-{order_id:08X}-{game['id']:08X}"
                db.execute("""INSERT INTO order_items
                    (order_id,game_id,title,price_cents,license_key) VALUES (?,?,?,?,?)""",
                    (order_id,game["id"],game["title"],game["price_cents"],license_key))
