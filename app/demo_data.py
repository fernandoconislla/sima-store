"""Fictional game store seed data: amounts in US cents (USD)."""
DEMO_PASSWORD = "SimaStoreDemo!"
DEMO_USERS = (
    (101, "Alice Johnson", "alice@sima-store.test"),
    (102, "Bob Smith", "bob@sima-store.test"),
)
# Reserved 555-01xx phone numbers and TEST-NET-1 addresses are fictional.
# Sample IPs are stored fields; never replaced by a real client address.
DEMO_PROFILES = {
    "alice@sima-store.test": {
        "phone": "+1-202-555-0142",
        "billing_address": "100 Demo Street, Seattle",
        "date_of_birth": "1995-06-15",
        "last_login_ip": "192.0.2.10",
    },
    "bob@sima-store.test": {
        "phone": "+1-202-555-0168",
        "billing_address": "200 Example Avenue, Portland",
        "date_of_birth": "1993-09-21",
        "last_login_ip": "192.0.2.11",
    },
}
GAMES = (
    (1001, "Grand Theft Auto VI", "Explore Vice City and the state of Leonida in Rockstar's open-world crime adventure.", "PS5", 7990, "/images/gta-vi.svg"),
    (1002, "Call of Duty: Modern Warfare 4", "Experience a blockbuster military shooter with cinematic action and multiplayer combat.", "PS5", 4990, "/images/modern-warfare-4.svg"),
    (1003, "Resident Evil Requiem", "Survive a chilling new chapter of Resident Evil, blending horror, investigation and action.", "PS5", 5990, "/images/resident-evil-requiem.svg"),
    (1004, "Marvel's Wolverine", "Take on a brutal, cinematic superhero adventure starring Wolverine on PlayStation 5.", "PS5", 8990, "/images/marvels-wolverine.svg"),
    (1005, "EA SPORTS FC 27", "Take the pitch with world-class football clubs, players and competitive game modes.", "PS5", 2990, "/images/ea-sports-fc-27.svg"),
)

# Inventory capacities are fictional units per platform, not pre-activated keys.
# Stock available is capacity minus the number of issued licenses in SQLite.
GAME_OFFERS = (
    (1001, "PS5", 7990, 10),
    (1001, "Xbox Series X|S", 7990, 10),
    (1002, "PS5", 4990, 10),
    (1002, "Xbox Series X|S", 4990, 10),
    (1002, "PC", 4990, 10),
    (1003, "PS5", 5990, 10),
    (1003, "Xbox Series X|S", 5990, 10),
    (1003, "PC", 5990, 10),
    (1004, "PS5", 8990, 10),
    (1005, "PS5", 2990, 10),
    (1005, "Xbox Series X|S", 2990, 10),
    (1005, "PC", 2990, 10),
)

# One initial purchase and one owned game per demo account.
DEMO_ORDERS = (
    (5001, "alice@sima-store.test", (1001,), "2026-12-01T15:00:00.000Z"),
    (5003, "bob@sima-store.test", (1004,), "2026-12-01T17:00:00.000Z"),
)

# Retired seed-only purchases. Used to migrate old volumes without deleting
# orders whose contents or ownership were customized by a lab user.
LEGACY_EXTRA_DEMO_ORDERS = (
    (5002, "alice@sima-store.test", (1002, 1003), "2026-12-02T16:00:00.000Z"),
    (5004, "bob@sima-store.test", (1003, 1005), "2026-12-02T18:00:00.000Z"),
)
