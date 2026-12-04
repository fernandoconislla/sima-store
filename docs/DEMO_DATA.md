# SIMA Store — Demo data

## Five-game catalog

| ID | Title | Platform | Demo price USD | Original demo SVG |
|---:|---|---|---:|---|
| 1001 | Grand Theft Auto VI | PS5 | 79.90 | `/images/gta-vi.svg` |
| 1002 | Call of Duty: Modern Warfare 4 | PS5 | 49.90 | `/images/modern-warfare-4.svg` |
| 1003 | Resident Evil Requiem | PS5 | 59.90 | `/images/resident-evil-requiem.svg` |
| 1004 | Marvel's Wolverine | PS5 | 89.90 | `/images/marvels-wolverine.svg` |
| 1005 | EA SPORTS FC 27 | PS5 | 29.90 | `/images/ea-sports-fc-27.svg` |

## Demo accounts

| ID | Name | Email | Password |
|---:|---|---|---|
| 101 | Alice Johnson | `alice@sima-store.test` | `SimaStoreDemo!` |
| 102 | Bob Smith | `bob@sima-store.test` | `SimaStoreDemo!` |

## Fictional personal data for M6

The following seven fields are returned by `GET /api/me` exclusively for the authenticated user. Values are intentionally fictitious, including IP addresses from the reserved TEST-NET-1 documentation range.

| Field | Alice (ID 101) | Bob (ID 102) |
|---|---|---|
| `id` | 101 | 102 |
| `name` | Alice Johnson | Bob Smith |
| `email` | alice@sima-store.test | bob@sima-store.test |
| `phone` | +1-202-555-0142 | +1-202-555-0168 |
| `billing_address` | 100 Demo Street, Seattle | 200 Example Avenue, Portland |
| `date_of_birth` | 1995-06-15 | 1993-09-21 |
| `last_login_ip` | 192.0.2.10 | 192.0.2.11 |

Newly registered users keep their existing three-field registration response and receive `null` for the four new optional profile attributes until explicitly populated. The demo importer upgrades older SQLite databases in place, fills absent data without overwriting non-null custom values, and preserves existing orders and password hashes.

## Seeded orders

| Order | Customer | Games | Total USD | UTC date |
|---:|---|---|---:|---|
| 5001 | Alice | 1001 | 79.90 | 2026-12-01T15:00:00Z |
| 5003 | Bob | 1004 | 89.90 | 2026-12-01T17:00:00Z |

Alice's initial library includes `[1001]`; Bob's initial library includes `[1004]`. Each fictional activation key follows the format `SIMA-XXXXXXXX-XXXXXXXX-XXXXXXXX`.

The database is initialized on FastAPI startup without duplicating existing records. On older volumes, the retired seed orders `5002` and `5004` are deleted only when the customer, timestamp, total, game IDs, prices, and original license keys still match; customized and newly placed orders are preserved. If an existing SQLite file contains conflicting IDs, demo account IDs may differ. Use a new database for the original IDs.

Existing installations automatically migrate the old default demo password, without modifying custom passwords or orders. Previously seeded Spanish game descriptions are translated to English only when the existing values match the original demo text. Prices are fictional USD amounts, not converted exchange rates.

These are real commercial game titles included only as demo catalog entries. Prices are illustrative, covers are original sample artwork and the activation keys are nonfunctional. SIMA Store is not affiliated with game publishers. Upgrading an existing database renames the legacy sample products and their order-item titles without deleting orders, accounts, license keys or customized descriptions.

## Reseller stock and bulk licenses

Each platform offer begins with ten fictitious license units, less existing issued keys.
`GET /api/games/{id}` lists `offers` with platform, price, currency and remaining units. 
`POST /api/orders` accepts either legacy `game_ids` (repetitions mean separate PS5 units) or 
`items`, e.g. `{"items":[{"game_id":1001,"platform":"PS5","quantity":3}]}`. A three-unit order issues 
three unique activation keys, each with its own `order_items` record; the library returns all three.
Purchases are transactional, so any unavailable platform or insufficient stock rejects the entire order.
The stock is derived from the total number of issued keys across all users, never client-supplied.
Historical `order_items` rows are migrated to PS5 without changing key values or user purchases.

## Swagger examples for Alice

The unified OpenAPI document now displays sample request and response JSON backed by the seeded Alice account (ID 101). You can use `POST /api/auth/login` with the demo email and password, then authorize the Swagger HTTPBearer scheme to inspect Alice's profile, one order, and one digital key. The existing seeded license `SIMA-00000065-00001389-000003E9` works with game `1001` on the License Validator when the separate service API key is supplied.

The sample request for `POST /api/orders` buys three PS5 licenses for game `1001`, which Alice already owns, to demonstrate reseller repeat purchases. The `POST /api/auth/register` operation remains a **new-account** example, because Alice is already registered and repeating her registration correctly yields HTTP 409. JWTs, new order IDs, and creation timestamps are runtime values, not fixed example credentials.
