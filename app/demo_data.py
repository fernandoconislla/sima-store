"""Datos fijos de la tienda ficticia: importes en centavos de PEN."""
DEMO_PASSWORD = "SimaStoreDemo!"
DEMO_USERS = (
    (101, "Alice", "alice@sima-store.test"),
    (102, "Bob", "bob@sima-store.test"),
)
GAMES = (
    (1001, "Neon Protocol", "Una aventura de ciencia ficción en una metrópolis iluminada por neones.", "PC", 7990, "/images/neon-protocol.svg"),
    (1002, "Void Runner", "Explora estaciones espaciales y completa misiones de supervivencia.", "PC", 4990, "/images/void-runner.svg"),
    (1003, "Arcane Frontier", "Aventuras de fantasía en un mundo de ruinas y misterios.", "PC", 5990, "/images/arcane-frontier.svg"),
    (1004, "Echoes of Titan", "Descubre secretos en una colonia remota del sistema solar.", "PC", 8990, "/images/echoes-of-titan.svg"),
    (1005, "Pixel Odyssey", "Plataformas y exploración en un universo de estilo retro.", "PC", 2990, "/images/pixel-odyssey.svg"),
)
DEMO_ORDERS = (
    (5001, "alice@sima-store.test", (1001,), "2026-12-01T15:00:00.000Z"),
    (5002, "alice@sima-store.test", (1002, 1003), "2026-12-02T16:00:00.000Z"),
    (5003, "bob@sima-store.test", (1004,), "2026-12-01T17:00:00.000Z"),
    (5004, "bob@sima-store.test", (1003, 1005), "2026-12-02T18:00:00.000Z"),
)
