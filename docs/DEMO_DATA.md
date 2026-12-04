# SIMA Store — Datos de demostración

## Catálogo de 5 videojuegos

| ID | Título | Plataforma | Precio PEN | Portada SVG |
|---:|---|---|---:|---|
| 1001 | Neon Protocol | PC | 79.90 | `/images/neon-protocol.svg` |
| 1002 | Void Runner | PC | 49.90 | `/images/void-runner.svg` |
| 1003 | Arcane Frontier | PC | 59.90 | `/images/arcane-frontier.svg` |
| 1004 | Echoes of Titan | PC | 89.90 | `/images/echoes-of-titan.svg` |
| 1005 | Pixel Odyssey | PC | 29.90 | `/images/pixel-odyssey.svg` |

## Usuarios

| ID | Nombre | Correo | Contraseña |
|---:|---|---|---|
| 101 | Alice | `alice@sima-store.test` | `SimaStoreDemo!` |
| 102 | Bob | `bob@sima-store.test` | `SimaStoreDemo!` |

## Pedidos precargados

| Pedido | Usuario | Videojuegos | Total PEN | Fecha UTC |
|---:|---|---|---:|---|
| 5001 | Alice | 1001 | 79.90 | 2026-12-01T15:00:00Z |
| 5002 | Alice | 1002, 1003 | 109.80 | 2026-12-02T16:00:00Z |
| 5003 | Bob | 1004 | 89.90 | 2026-12-01T17:00:00Z |
| 5004 | Bob | 1003, 1005 | 89.80 | 2026-12-02T18:00:00Z |

La biblioteca de Alice contiene `[1002,1003,1001]`; la de Bob, `[1003,1005,1004]`. Cada licencia ficticia sigue el formato `SIMA-XXXXXXXX-XXXXXXXX-XXXXXXXX`.

La base se inicializa al iniciar FastAPI, sin duplicar datos existentes. Si el archivo SQLite ya contiene otros registros, los identificadores demo podrían diferir cuando exista un conflicto previo. Para reproducir los IDs exactos, utiliza una base nueva.

Las instalaciones anteriores con el volumen SQLite conservado migran automáticamente la contraseña demo antigua al nuevo valor, sin modificar las contraseñas personalizadas ni los pedidos.
