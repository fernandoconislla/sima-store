# SIMA Store — Demo data

## Twenty-game catalog

| ID | Title | Platform | Demo price USD | Original demo cover |
|---:|---|---|---:|---|
| 1001 | Grand Theft Auto VI | PS5 | 79.90 | `/images/gta-vi-pixel.webp` |
| 1002 | Call of Duty: Modern Warfare 4 | PS5 | 49.90 | `/images/call-of-duty-modern-warfare-4-pixel.webp` |
| 1003 | Resident Evil Requiem | PS5 | 59.90 | `/images/resident-evil-requiem-pixel.webp` |
| 1004 | Marvel's Wolverine | PS5 | 89.90 | `/images/marvels-wolverine-pixel.webp` |
| 1005 | EA SPORTS FC 27 | PS5 | 29.90 | `/images/ea-sports-fc-27-pixel.webp` |
| 1006 | Clair Obscur: Expedition 33 | PS5, Xbox Series X\|S, PC | 49.90 | `/images/clair-obscur-expedition-33-pixel.webp` |
| 1007 | Assassin's Creed Shadows | PS5, Xbox Series X\|S, PC | 69.90 | `/images/assassins-creed-shadows-pixel.webp` |
| 1008 | DOOM: The Dark Ages | PS5, Xbox Series X\|S, PC | 69.90 | `/images/doom-the-dark-ages-pixel.webp` |
| 1009 | Monster Hunter Wilds | PS5, Xbox Series X\|S, PC | 59.90 | `/images/monster-hunter-wilds-pixel.webp` |
| 1010 | Ghost of Yōtei | PS5 | 69.90 | `/images/ghost-of-yotei-pixel.webp` |
| 1011 | Death Stranding 2: On the Beach | PS5 | 69.90 | `/images/death-stranding-2-pixel.webp` |
| 1012 | Borderlands 4 | PS5, Xbox Series X\|S, PC | 69.90 | `/images/borderlands-4-pixel.webp` |
| 1013 | Kingdom Come: Deliverance II | PS5, Xbox Series X\|S, PC | 59.90 | `/images/kingdom-come-deliverance-ii-pixel.webp` |
| 1014 | Split Fiction | PS5, Xbox Series X\|S, PC | 49.90 | `/images/split-fiction-pixel.webp` |
| 1015 | Silent Hill f | PS5, Xbox Series X\|S, PC | 59.90 | `/images/silent-hill-f-pixel.webp` |
| 1016 | Metal Gear Solid Delta: Snake Eater | PS5, Xbox Series X\|S, PC | 59.90 | `/images/metal-gear-solid-delta-pixel.webp` |
| 1017 | Elden Ring Nightreign | PS5, Xbox Series X\|S, PC | 39.90 | `/images/elden-ring-nightreign-pixel.webp` |
| 1018 | Hollow Knight: Silksong | PS5, Xbox Series X\|S, PC | 29.90 | `/images/hollow-knight-silksong-pixel.webp` |
| 1019 | Battlefield 6 | PS5, Xbox Series X\|S, PC | 69.90 | `/images/battlefield-6-pixel.webp` |
| 1020 | Pragmata | PS5, Xbox Series X\|S, PC | 59.90 | `/images/pragmata-pixel.webp` |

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

The default state contains exactly **one order with one game and one license per user**: Alice has order `5001` (game `1001`) and Bob has order `5003` (game `1004`). Reset Lab Data restores this state even if either account bought additional games during a previous training session. Alice's initial library includes `[1001]`; Bob's initial library includes `[1004]`. Each fictional activation key follows the format `SIMA-XXXXXXXX-XXXXXXXX-XXXXXXXX`.

The clean baseline is restored with **Reset Lab Data**. After reset, there are exactly two seeded orders (5001 for Alice, 5003 for Bob), each with one license. No extra migration or import of previous purchases is required for this training workflow. If an existing SQLite file contains conflicting IDs, demo account IDs may differ. Use a new database for the original IDs.

Existing installations automatically migrate the old default demo password, without modifying custom passwords or orders. Previously seeded Spanish game descriptions are translated to English only when the existing values match the original demo text. Prices are fictional USD amounts, not converted exchange rates.

The catalog has twenty distinct games and twenty individually stored pixel-art WebP covers (IDs 1001–1020). All covers are non-official reinterpretations inspired by each game's setting, not copies of official artwork. Some of the latest covers were individually adapted from source scenes created during illustration drafting. The first five games retain their original IDs and fictional USD prices; new game IDs are 1006–1020. Every WebP is 640 × 960 pixels and is served under /images/ with image/webp content type. The seven revised covers (games 1010, 1013, 1015, 1016, 1017, 1019 and 1020) replace earlier illustrations at their existing image paths; no API schema or endpoint change is required. All twenty image responses are checked for distinct asset content in automated tests. Each platform offer starts with ten fictional license units. The public catalog includes all twenty titles, while `purchased` is derived from the authenticated account's actual orders. Reset Lab Data restores all twenty game rows and their offers, with Alice initially owning game 1001 and Bob initially owning game 1004.

These are real commercial game titles included only as demo catalog entries. Prices are illustrative, covers are original sample artwork and the activation keys are nonfunctional. SIMA Store is not affiliated with game publishers. Upgrading an existing database renames the legacy sample products and their order-item titles without deleting orders, accounts, license keys or customized descriptions.

## Stock, owned games, and one license per game

Each platform offer begins with ten fictitious license units, less existing issued keys.
`GET /api/games` and `GET /api/games/{id}` add `purchased`: true for any game with an existing license belonging to the JWT user, across platforms; false for guests or users without a purchase.

`POST /api/orders` accepts legacy `{"game_ids":[1005]}` and `{"items":[{"game_id":1005,"platform":"PS5","quantity":1}]}`. A customer can purchase each game only once, regardless of platform. Duplicate IDs or `quantity` above one are invalid (HTTP 400). Existing ownership returns `409 GAME_ALREADY_PURCHASED`. Stock is enforced atomically per platform, and a database insert trigger prevents newly issued duplicates. Reset Lab Data recreates the baseline: Alice owns 1001, Bob owns 1004, and other games start unpurchased.

## Swagger examples for Alice

The unified OpenAPI document now displays sample request and response JSON backed by the seeded Alice account (ID 101). You can use `POST /api/auth/login` with the demo email and password, then authorize the Swagger HTTPBearer scheme to inspect Alice's profile, one order, and one digital key. The existing seeded license `SIMA-00000065-00001389-000003E9` works with game `1001` on the License Validator when the separate service API key is supplied.

The sample request for `POST /api/orders` purchases one PS5 license for game `1005`, which Alice does not own in the fresh demo. The `POST /api/auth/register` operation remains a **new-account** example, because Alice is already registered and repeating her registration correctly yields HTTP 409. JWTs, new order IDs, and creation timestamps are runtime values, not fixed example credentials.
