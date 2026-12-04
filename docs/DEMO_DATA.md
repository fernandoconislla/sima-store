# SIMA Store — Demo data

## Five-game catalog

| ID | Title | Platform | Price USD | SVG cover |
|---:|---|---|---:|---|
| 1001 | Neon Protocol | PC | 79.90 | `/images/neon-protocol.svg` |
| 1002 | Void Runner | PC | 49.90 | `/images/void-runner.svg` |
| 1003 | Arcane Frontier | PC | 59.90 | `/images/arcane-frontier.svg` |
| 1004 | Echoes of Titan | PC | 89.90 | `/images/echoes-of-titan.svg` |
| 1005 | Pixel Odyssey | PC | 29.90 | `/images/pixel-odyssey.svg` |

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
