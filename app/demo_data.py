"""Fictional game store seed data: amounts in US cents (USD)."""
DEMO_PASSWORD = "SimaStoreDemo!"
DEMO_USERS = (
    (101, "Alice", "alice@sima-store.test"),
    (102, "Bob", "bob@sima-store.test"),
)
GAMES = (
    (1001, "Grand Theft Auto VI", "Explore Vice City and the state of Leonida in Rockstar's open-world crime adventure.", "PS5", 7990, "/images/gta-vi.svg"),
    (1002, "Call of Duty: Modern Warfare 4", "Experience a blockbuster military shooter with cinematic action and multiplayer combat.", "PS5", 4990, "/images/modern-warfare-4.svg"),
    (1003, "Resident Evil Requiem", "Survive a chilling new chapter of Resident Evil, blending horror, investigation and action.", "PS5", 5990, "/images/resident-evil-requiem.svg"),
    (1004, "Marvel's Wolverine", "Take on a brutal, cinematic superhero adventure starring Wolverine on PlayStation 5.", "PS5", 8990, "/images/marvels-wolverine.svg"),
    (1005, "EA SPORTS FC 27", "Take the pitch with world-class football clubs, players and competitive game modes.", "PS5", 2990, "/images/ea-sports-fc-27.svg"),
)

DEMO_ORDERS = (
    (5001, "alice@sima-store.test", (1001,), "2026-12-01T15:00:00.000Z"),
    (5002, "alice@sima-store.test", (1002, 1003), "2026-12-02T16:00:00.000Z"),
    (5003, "bob@sima-store.test", (1004,), "2026-12-01T17:00:00.000Z"),
    (5004, "bob@sima-store.test", (1003, 1005), "2026-12-02T18:00:00.000Z"),
)
