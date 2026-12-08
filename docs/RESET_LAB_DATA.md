# SIMA Store: Reset Lab Data

The action appears at **Account → LAB SETTINGS → Reset Lab Data** for both signed-in and Guest users.

Android presents a native Material confirmation dialog with **Cancel** and **Reset lab**; it never asks for a code. Only the explicit positive action sends `POST /api/lab/reset`. Neither an API key nor a customer JWT is required; the M1 license validator key is separate and unchanged.

The backend resets SQLite within a transaction: two demo accounts, two seeded orders, their license keys, twenty games, game/platform offers and stock. It increments the JWT generation to invalidate previous sessions. After the server confirms `status=reset`, Android clears PIN hashes, local catalogue and library index, encrypted license files, cart, cached network state and session preferences, **preserving** the configured backend IP/port. Failure of the server reset does not clear Android data. On local cleanup failure, Android reports a partial reset instead of claiming success.

**Training network only:** The reset endpoint has no server-side authentication. The native confirmation prevents accidental taps but is *not* an authorization control for remote clients. Any client that can reach `POST /api/lab/reset` can reset the demo environment. Restrict port 8100 to an isolated, trusted training network; do not expose it to untrusted networks or the public internet.

After reset, Alice owns game 1001 and Bob owns game 1004. Authenticated catalog and detail requests return `purchased: true` for those games and `false` for unowned games; guests always receive false. The reset recreates the twenty-game baseline without importing previous purchases, and the SQLite trigger keeps the one-license-per-game rule active.

The reset endpoint remains absent from Swagger. OWASP lab vulnerabilities remain unchanged.
