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
| 101 | Alice | `alice@sima-store.test` | `SimaStoreDemo!` |
| 102 | Bob | `bob@sima-store.test` | `SimaStoreDemo!` |

## Seeded orders

| Order | Customer | Games | Total USD | UTC date |
|---:|---|---|---:|---|
| 5001 | Alice | 1001 | 79.90 | 2026-12-01T15:00:00Z |
| 5002 | Alice | 1002, 1003 | 109.80 | 2026-12-02T16:00:00Z |
| 5003 | Bob | 1004 | 89.90 | 2026-12-01T17:00:00Z |
| 5004 | Bob | 1003, 1005 | 89.80 | 2026-12-02T18:00:00Z |

Alice's library includes `[1002,1003,1001]`; Bob's library includes `[1003,1005,1004]`. Each fictional activation key follows the format `SIMA-XXXXXXXX-XXXXXXXX-XXXXXXXX`.

The database is initialized on FastAPI startup without duplicating existing records. If an existing SQLite file contains conflicting IDs, demo account IDs may differ. Use a new database for the original IDs.

Existing installations automatically migrate the old default demo password, without modifying custom passwords or orders. Previously seeded Spanish game descriptions are translated to English only when the existing values match the original demo text. Prices are fictional USD amounts, not converted exchange rates.

These are real commercial game titles included only as demo catalog entries. Prices are illustrative, covers are original sample artwork and the activation keys are nonfunctional. SIMA Store is not affiliated with game publishers. Upgrading an existing database renames the legacy sample products and their order-item titles without deleting orders, accounts, license keys or customized descriptions.
