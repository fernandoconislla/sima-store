# SIMA Store Android — current source state

**Authoritative source:** GitHub `fernandoconislla/sima-store`, branch `main`, directory `android/`. This describes the current committed source, not the earlier imported `SIMAStore.zip` snapshot. GitHub Actions executes Android debug build + JVM unit tests. End-to-end flows and exploitability on a real emulator still require explicit instrumented/device checks.

## Technical stack

- Java 17 + Android XML Views + Material components
- Package/application ID: `com.simastore`
- Gradle Kotlin DSL; minSdk 26, target/compile SDK 37
- FastAPI backend configured by IP:port from Android; port 8100 typical
- On-device SQLite `sima_local.db`, SharedPreferences, and deliberately weak per-user encrypted license vault (M10)
- English-language UI and USD pricing

## Current screens and navigation

| Destination | Implementation | Behavior |
| --- | --- | --- |
| Store | `MainActivity` / `StoreFragment` | Catalog of 20 titles, 300 ms search debounce, online-first + offline SQLite M4 fallback |
| Detail | `GameDetailActivity` | PS5 storefront, purchase/added/cart state, backend `purchased` |
| Cart | `CartActivity` | One PS5 license per game, client-owned prevention and backend purchase validation |
| Library | `PinActivity` -> `ProtectedLibraryActivity` / `LibraryFragment` | Session and local PIN in normal UI, independent exported-Activity defect for M8.2 |
| Orders | `OrdersFragment` | JWT purchase history |
| Account | `AccountFragment` / `ProfileActivity` | Sign in/out, fictional PII, root detection in profile |
| Lab | `LabFragment`, `ServerConfigDialog` | Verified server configuration and Reset Lab Data |

Five lower-nav items: Store, Library, Orders, Account, Lab. Library launches a guarded Activity while preserving the previous selected main tab. A canceled PIN does not report completed PIN setup; the main activity restores its selection and pending library user on recreation.

**Initial routing:** no server -> Lab Settings; saved server -> Store. On Connect the candidate URL must pass a JSON GET `/api/games` before it is written; successful manual connection stays in Lab and displays confirmation. A failed attempt does not overwrite the prior saved address. Server availability may change later; Store offline fallback remains.

**Catalog artwork:** the FastAPI `image` field is authoritative. `GameCoverLoader` fetches same-origin WebP paths, provides a memory cache and persistent origin-scoped disk cache, and never uses a game-ID image mapping. Offline browsing reads only previously cached images and shows a neutral placeholder otherwise. The 20 duplicate packaged WebP files and the obsolete game-ID image resolver have been removed. Five older unused XML illustration drawables are retained unchanged for compatibility.

**Platform policy:** Android supports **PS5 only**, with no platform-selection UI; the backend's `game_ids` order contract defaults to PS5. The server's other offers are not reflected in Android UI.

**Lab reset:** server reset confirmed before local clear; maintains the configured server; returns to Store as Guest.

## OWASP educational behavior — do not 'fix' accidentally

| Scenario | Intended client behavior |
| --- | --- |
| M1 | Service validation API key hardcoded in APK |
| M2 | jsoup 1.14.3 training dependency |
| M3 | Unlimited 4-digit PIN attempts |
| M4 | SQL concatenation in offline Store SQLite search |
| M5 | Standard HTTPS trust checks without certificate pinning |
| M6 | Fake profile PII logged to Logcat |
| M7 | Local root detection restricting Profile only |
| M8.1 | Intentionally debuggable release-like build |
| M8.2 | Exported ProtectedLibraryActivity bypasses PIN (valid session needed) |
| M9 | JWT in clear-text app SharedPreferences |
| M10 | AES-encrypted local license vault with fixed APK-recoverable key |

No emulator exploit validation is implied by this document.

## Remaining follow-up validations

1. Confirm first-run Lab connectivity and saved-server restart behavior on Genymotion.
2. On an emulator, synchronize all 20 remote WebP images, verify the correct covers in every screen, then turn on manual offline and verify disk-only images after an app restart; test a missing cache entry and switching server origins.
3. Confirm Library PIN cancel, successful verification, screen rotation and return navigation.
4. Confirm guest/Alice/Bob sessions, checkout, purchased states, Library and Reset.
5. Run `connectedDebugAndroidTest` and OWASP challenge walkthroughs separately.

Historical findings from the original ZIP are superseded by the source in `android/`; avoid using old ZIP findings as the current state.
