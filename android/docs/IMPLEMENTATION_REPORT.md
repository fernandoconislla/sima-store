# SIMA Store — Android implementation report

**Scope:** source under `android/` only. Backend FastAPI, seed data, Swagger/OpenAPI and the public image library are not modified by the Android developer.

## Recent Android changes

### Single-platform catalog

The app deliberately sells one platform, **PS5**, across all cards and the game detail/checkout flow. The app uses `game_ids` in `POST /api/orders`; the backend interprets that payload as one PS5 key per game. There is no platform picker and no request to expand `GET /api/games` for other platforms. The API's `purchased` flag still reflects ownership of that game across platforms.

### Artwork

All 20 game covers are loaded through the existing FastAPI `image` field, never from packaged ID-mapped WebP assets. `GameCoverUrl` validates same-origin paths and separates cache keys by configured backend; `GameCoverLoader` downloads/decompresses WebP asynchronously, rejects HTTP redirects, deduplicates in-flight requests, and uses both LRU memory and persistent disk caches. The Store precaches all 20 images after full catalog sync, while Library sync precaches owned covers. All screens use the same loader and display a neutral placeholder on cache misses or failed downloads. Manual offline mode never initiates HTTP requests. The 20 duplicate WebP files and obsolete resolver/test have been removed. Five old unused XML illustration drawables remain as noncatalog compatibility resources.

### Server configuration / Lab

`ServerConfigDialog` validates the candidate `IP:PORT` (or HTTPS equivalent) using an actual network GET to `/api/games`, expects HTTP 200 and a JSON array, and only then invokes `ServerConfigStore.saveAddress`. Invalid/unreachable candidates leave the dialog open and do not replace the previous IP. In Lab, a successful manually verified connection displays a persistent success confirmation without leaving Lab Settings. A previously configured but temporarily unavailable server does not block Store's offline-first fallback at startup.

`Reset Lab Data` remains in Lab, requires explicit confirmation, calls the existing server endpoint first, and then clears local files and preferences other than saved server settings.

### Library navigation

The normal Library nav action starts Login as needed followed by local PIN setup or verification. Library opens in `ProtectedLibraryActivity` only after a successful PIN result. Its launcher is intentionally a modal action; the main tab selection is preserved for return/cancel. `LoginActivity` no longer converts a canceled PIN setup into a successful PIN-setup result. `MainActivity` preserves active tab and pending Library user across recreation, without storing a new copy of the JWT in its saved-state Bundle.

The exported `ProtectedLibraryActivity` remains intentionally PIN-bypassable for M8.2. **Do not add a PIN guard in that Activity**, as this would destroy the challenge. PIN attempts remain unlimited (M3).

## Intentional OWASP mobile exercises

- M1: recoverable service API key for license validation
- M2: vulnerable jsoup 1.14.3 dependency
- M3: local PIN verification without rate limiting
- M4: SQL injection in local offline Store search to reveal demo PIN hash
- M5: HTTPS without certificate pinning; no permissive trust manager
- M6: fake PII in Logcat on login
- M7: bypassable root check in Profile
- M8.1: debuggable release-like APK
- M8.2: exported ProtectedLibraryActivity with session-only validation
- M9: unencrypted JWT in SharedPreferences
- M10: AES/GCM vault with a hardcoded app key, decryptable offline for the lab

Library UI intentionally contains no search box. Legacy `LibraryIndexStore.search` and its instrumented test remain in source for compatibility, but **M4's supported learner entry point is Store offline search**.

## Validation distinction

The `.github/workflows/android.yml` job builds an Android debug APK and executes JVM unit tests. It does not run emulator instrumented tests or verify exploitability. Verify on emulator: onboarding, unreachable server handling, connectivity persistence, all 20 covers, Library PIN/cancellation/rotation, PS5 purchase, purchased/duplicate-purchase state, offline library, reset behavior, and each OWASP walkthrough.

## Historical documentation

Earlier reports discussed an APK not fully imported from ZIP, five demo games, old Library search, or `ActivationKeyActivity` as the exported M8.2 entry. Those descriptions are historical and should not be used to infer the current committed app behavior.
