"""SQLite persistence, no ORM or separate database server."""
from __future__ import annotations

import sqlite3
from contextlib import closing, contextmanager
from datetime import datetime, timezone
from pathlib import Path
from collections.abc import Iterator
from .demo_data import (DEMO_ORDERS, DEMO_PASSWORD, DEMO_PROFILES, DEMO_USERS,
                        GAMES, GAME_OFFERS)
from .security import hash_password, check_password

SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    email TEXT NOT NULL COLLATE NOCASE UNIQUE,
    password_hash TEXT NOT NULL,
    created_at TEXT NOT NULL,
    phone TEXT,
    billing_address TEXT,
    date_of_birth TEXT,
    last_login_ip TEXT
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
CREATE TABLE IF NOT EXISTS game_offers (
    game_id INTEGER NOT NULL REFERENCES games(id),
    platform TEXT NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
    stock_total INTEGER NOT NULL CHECK (stock_total >= 0),
    PRIMARY KEY (game_id, platform)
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
    platform TEXT NOT NULL DEFAULT 'PS5',
    title TEXT NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
    license_key TEXT NOT NULL UNIQUE
);
CREATE INDEX IF NOT EXISTS idx_orders_user ON orders(user_id);
CREATE INDEX IF NOT EXISTS idx_items_game ON order_items(game_id);
CREATE TABLE IF NOT EXISTS lab_reset_generation (
    id INTEGER PRIMARY KEY CHECK(id=1),
    generation INTEGER NOT NULL DEFAULT 0
);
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
        conn.execute("BEGIN IMMEDIATE")
        # SQLite CREATE TABLE IF NOT EXISTS does not add columns to old volumes.
        # Add only missing nullable columns, leaving pre-existing rows intact.
        existing_columns = {
            row["name"] for row in conn.execute("PRAGMA table_info(users)").fetchall()
        }
        for column in ("phone", "billing_address", "date_of_birth", "last_login_ip"):
            if column not in existing_columns:
                conn.execute(f"ALTER TABLE users ADD COLUMN {column} TEXT")
        # SQLite cannot DROP a UNIQUE table constraint. Rebuild only old
        # order_items tables, preserving IDs and issued license keys.
        items_sql = conn.execute(
            "SELECT sql FROM sqlite_master WHERE type='table' AND name='order_items'"
        ).fetchone()["sql"]
        item_columns = {
            row["name"] for row in conn.execute("PRAGMA table_info(order_items)")
        }
        if "platform" not in item_columns or "UNIQUE (order_id, game_id)" in items_sql:
            old_has_platform = "platform" in item_columns
            conn.execute("ALTER TABLE order_items RENAME TO order_items_legacy")
            conn.execute("""CREATE TABLE order_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id INTEGER NOT NULL REFERENCES orders(id),
                game_id INTEGER NOT NULL REFERENCES games(id),
                platform TEXT NOT NULL DEFAULT 'PS5',
                title TEXT NOT NULL,
                price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
                license_key TEXT NOT NULL UNIQUE
            )""")
            source_platform = "platform" if old_has_platform else "'PS5'"
            conn.execute(
                "INSERT INTO order_items "
                "(id,order_id,game_id,platform,title,price_cents,license_key) "
                f"SELECT id,order_id,game_id,{source_platform},title,price_cents,"
                "license_key FROM order_items_legacy"
            )
            conn.execute("DROP TABLE order_items_legacy")
            conn.execute("CREATE INDEX IF NOT EXISTS idx_items_game ON order_items(game_id)")
        # SQL-level purchase guard: an account cannot acquire the same game
        # twice even through direct database inserts or another API worker.
        conn.execute("""CREATE TRIGGER IF NOT EXISTS trg_one_purchase_per_user_game
            BEFORE INSERT ON order_items
            WHEN EXISTS (
                SELECT 1 FROM order_items oi
                JOIN orders prior ON prior.id=oi.order_id
                JOIN orders incoming ON incoming.id=NEW.order_id
                WHERE prior.user_id=incoming.user_id AND oi.game_id=NEW.game_id
            )
            BEGIN
                SELECT RAISE(ABORT, 'GAME_ALREADY_PURCHASED');
            END
        """)
        conn.commit()
    finally:
        conn.close()

    with transaction(path) as db:
        for game in GAMES:
            db.execute("""INSERT OR IGNORE INTO games
                (id,title,description,platform,price_cents,image) VALUES (?,?,?,?,?,?)""", game)
        for offer in GAME_OFFERS:
            db.execute("""INSERT OR IGNORE INTO game_offers
                (game_id,platform,price_cents,stock_total) VALUES (?,?,?,?)""", offer)
        # Correct stale bundled cover assignments in persistent SQLite volumes.
        # Older SVG assets and a cover belonging to a *different* seeded game
        # are legacy mistakes. Preserve deliberate custom paths, even WebP ones.
        bundled_covers = {game[5] for game in GAMES}
        for game in GAMES:
            game_id, canonical_cover = game[0], game[5]
            current = db.execute("SELECT image FROM games WHERE id=?", (game_id,)).fetchone()
            if current is None:
                continue
            image = current["image"]
            obsolete_svg = image.startswith("/images/") and image.lower().endswith(".svg")
            wrong_bundled_cover = image in bundled_covers and image != canonical_cover
            if obsolete_svg or wrong_bundled_cover:
                db.execute("UPDATE games SET image=? WHERE id=?", (canonical_cover, game_id))
        db.execute("UPDATE games SET active=0 WHERE id=1006 AND title='Iron Circuit'")
        # Replace only known legacy demo titles; retain IDs and prices.
        legacy_games = (
            (1001, "Neon Protocol", ("A sci-fi adventure in a neon-lit metropolis.", "Una aventura de ciencia ficción en una metrópolis iluminada por neones.")),
            (1002, "Void Runner", ("Explore space stations and complete survival missions.", "Explora estaciones espaciales y completa misiones de supervivencia.")),
            (1003, "Arcane Frontier", ("A fantasy adventure through a world of ruins and mysteries.", "Aventuras de fantasía en un mundo de ruinas y misterios.")),
            (1004, "Echoes of Titan", ("Uncover secrets in a remote colony of the solar system.", "Descubre secretos en una colonia remota del sistema solar.")),
            (1005, "Pixel Odyssey", ("Platforming and exploration in a retro-inspired universe.", "Plataformas y exploración en un universo de estilo retro.")),
        )
        for game, (game_id, old_title, old_descriptions) in zip(GAMES, legacy_games):
            db.execute("""UPDATE games SET title=?, platform=?, image=?
                          WHERE id=? AND title=?""",
                       (game[1], game[3], game[5], game_id, old_title))
            for old_description in old_descriptions:
                db.execute("""UPDATE games SET description=?
                              WHERE id=? AND title=? AND description=?""",
                           (game[2], game_id, game[1], old_description))
            # Update demo and purchased items without replacing license keys.
            db.execute("UPDATE order_items SET title=? WHERE game_id=? AND title=?",
                       (game[1], game_id, old_title))


    if seed_demo_data:
        seed_demo(path)


def seed_demo(path: str) -> None:
    """Idempotent: preserves orders and custom passwords, and migrates legacy demo hashes."""
    user_ids = {}
    with transaction(path) as db:
        for preferred_id, name, email in DEMO_USERS:
            row = db.execute("SELECT id,name,password_hash FROM users WHERE email=?", (email,)).fetchone()
            if row:
                user_ids[email] = row["id"]
                # Upgrade only untouched legacy display names; preserve custom names.
                original_name = "Alice" if email == "alice@sima-store.test" else "Bob"
                if row["name"] == original_name:
                    db.execute("UPDATE users SET name=? WHERE id=?", (name, row["id"]))
                # Backfill missing fictional details without overwriting custom data.
                for column, value in DEMO_PROFILES[email].items():
                    db.execute(f"UPDATE users SET {column}=? WHERE id=? AND {column} IS NULL",
                               (value, row["id"]))
                # Migrate only the known original demo credential.
                # Do not overwrite a custom password set by the user.
                if check_password("SimaDemo2026!", row["password_hash"]):
                    db.execute("UPDATE users SET password_hash=? WHERE id=?",
                               (hash_password(DEMO_PASSWORD), row["id"]))
                continue
            desired_id_used = db.execute("SELECT 1 FROM users WHERE id=?", (preferred_id,)).fetchone()
            now = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")
            hashed = hash_password(DEMO_PASSWORD)
            profile = DEMO_PROFILES[email]
            fields = (name, email, hashed, now, profile["phone"], profile["billing_address"],
                      profile["date_of_birth"], profile["last_login_ip"])
            if desired_id_used:
                cursor = db.execute("""INSERT INTO users
                    (name,email,password_hash,created_at,phone,billing_address,
                     date_of_birth,last_login_ip) VALUES (?,?,?,?,?,?,?,?)""", fields)
            else:
                cursor = db.execute("""INSERT INTO users
                    (id,name,email,password_hash,created_at,phone,billing_address,
                     date_of_birth,last_login_ip) VALUES (?,?,?,?,?,?,?,?,?)""",
                                    (preferred_id, *fields))
            user_ids[email] = cursor.lastrowid

        # Only an explicit Reset Lab Data request reinitializes purchase records.

        for order_id, email, game_ids, created_at in DEMO_ORDERS:
            user_id = user_ids[email]
            existing = db.execute("SELECT user_id FROM orders WHERE id=?", (order_id,)).fetchone()
            if existing:
                if existing["user_id"] != user_id:
                    raise RuntimeError(f"Conflicting demo order {order_id}")
                continue
            rows = []
            for game_id in game_ids:
                game = db.execute("SELECT id,title,price_cents,active FROM games WHERE id=?", (game_id,)).fetchone()
                if not game or not game["active"]:
                    raise RuntimeError(f"Demo game unavailable: {game_id}")
                rows.append(game)
            total = sum(game["price_cents"] for game in rows)
            db.execute("INSERT INTO orders (id,user_id,total_cents,created_at) VALUES (?,?,?,?)",
                       (order_id,user_id,total,created_at))
            for game in rows:
                license_key = f"SIMA-{user_id:08X}-{order_id:08X}-{game['id']:08X}"
                db.execute("""INSERT INTO order_items
                    (order_id,game_id,title,price_cents,license_key) VALUES (?,?,?,?,?)""",
                    (order_id,game["id"],game["title"],game["price_cents"],license_key))


def current_reset_generation(path: str) -> int:
    """Persistent reset counter. Tokens from previous lab epochs are invalid."""
    with closing(connect(path)) as db:
        row = db.execute(
            "SELECT generation FROM lab_reset_generation WHERE id=1"
        ).fetchone()
        return int(row["generation"]) if row else 0


def reset_lab_data(path: str) -> None:
    """Atomically replace all lab-owned business records with demo seed data.

    Keep SQLite schema, invalidate previous JWT generations, and do not modify
    deployment configuration, volume mappings, or the educational vulnerabilities.
    """
    from .demo_data import DEMO_ORDERS, DEMO_PASSWORD, DEMO_PROFILES, DEMO_USERS, GAMES, GAME_OFFERS
    with transaction(path) as db:
        db.execute("INSERT OR IGNORE INTO lab_reset_generation(id,generation) VALUES(1,0)")
        db.execute("UPDATE lab_reset_generation SET generation=generation+1 WHERE id=1")
        for table in ("order_items", "orders", "game_offers", "games", "users"):
            db.execute("DELETE FROM " + table)
        # Return auto-incrementing identifiers to the original empty-database state.
        db.execute("DELETE FROM sqlite_sequence WHERE name IN ('users','orders','order_items')")
        for game in GAMES:
            db.execute(
                "INSERT INTO games(id,title,description,platform,price_cents,image,active) "
                "VALUES(?,?,?,?,?,?,1)", game
            )
        for offer in GAME_OFFERS:
            db.execute(
                "INSERT INTO game_offers(game_id,platform,price_cents,stock_total) VALUES(?,?,?,?)",
                offer
            )
        users = {}
        for user_id, name, email in DEMO_USERS:
            p = DEMO_PROFILES[email]
            db.execute(
                "INSERT INTO users(id,name,email,password_hash,created_at,phone,"
                "billing_address,date_of_birth,last_login_ip) VALUES(?,?,?,?,?,?,?,?,?)",
                (user_id, name, email, hash_password(DEMO_PASSWORD),
                 datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
                 p["phone"], p["billing_address"], p["date_of_birth"], p["last_login_ip"])
            )
            users[email] = user_id
        prices = {g[0]: g[4] for g in GAMES}
        titles = {g[0]: g[1] for g in GAMES}
        for order_id, email, game_ids, created_at in DEMO_ORDERS:
            user_id = users[email]
            db.execute("INSERT INTO orders(id,user_id,total_cents,created_at) VALUES(?,?,?,?)",
                       (order_id, user_id, sum(prices[i] for i in game_ids), created_at))
            for game_id in game_ids:
                # Preserve the deterministic keys from the original demo fixtures.
                key = f"SIMA-{user_id:08X}-{order_id:08X}-{game_id:08X}"
                db.execute(
                    "INSERT INTO order_items(order_id,game_id,platform,title,price_cents,"
                    "license_key) VALUES(?,?,?,?,?,?)",
                    (order_id, game_id, "PS5", titles[game_id], prices[game_id], key)
                )
