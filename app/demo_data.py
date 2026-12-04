"""Fictional game store seed data: amounts in US cents (USD)."""
DEMO_PASSWORD = "SimaStoreDemo!"
DEMO_USERS = (
    (101, "Alice", "alice@sima-store.test"),
    (102, "Bob", "bob@sima-store.test"),
)
GAMES = (
    (1001, "Neon Protocol", "A sci-fi adventure in a neon-lit metropolis.", "PC", 7990, "/images/neon-protocol.svg"),
    (1002, "Void Runner", "Explore space stations and complete survival missions.", "PC", 4990, "/images/void-runner.svg"),
    (1003, "Arcane Frontier", "A fantasy adventure through a world of ruins and mysteries.", "PC", 5990, "/images/arcane-frontier.svg"),
    (1004, "Echoes of Titan", "Uncover secrets in a remote colony of the solar system.", "PC", 8990, "/images/echoes-of-titan.svg"),
    (1005, "Pixel Odyssey", "Platforming and exploration in a retro-inspired universe.", "PC", 2990, "/images/pixel-odyssey.svg"),
)
DEMO_ORDERS = (
    (5001, "alice@sima-store.test", (1001,), "2026-12-01T15:00:00.000Z"),
    (5002, "alice@sima-store.test", (1002, 1003), "2026-12-02T16:00:00.000Z"),
    (5003, "bob@sima-store.test", (1004,), "2026-12-01T17:00:00.000Z"),
    (5004, "bob@sima-store.test", (1003, 1005), "2026-12-02T18:00:00.000Z"),
)
