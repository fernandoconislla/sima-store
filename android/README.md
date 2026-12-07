# SIMA Store — Android client

SIMA Store is an intentionally vulnerable Android learning app for OWASP Mobile Top 10. The source-of-truth Android project is **this `android/` directory on `main`**, not the earlier SIMAStore.zip handoff. Java 17, XML Views, Gradle Kotlin DSL, `com.simastore`, minSdk 26, target/compile SDK 37. Currency USD; all customer-facing copy is English.

## Shared visual identity

SIMA Store and LLM Game Store use the same three official brand colors: neon green **`#39FF14`**, charcoal-black **`#151815`**, and white **`#FFFFFF`**. The Android source of truth is `app/src/main/res/values/colors.xml` with Material styling in `values/themes.xml` and `values-night/themes.xml`. Legacy Android resource names such as `sima_blue`, `sima_navy`, and `sima_violet` remain aliases to avoid changes to security lab code; their actual color values follow the shared palette.

Primary buttons use green with dark text, secondary buttons use a dark fill with green outline and text, and prices use green. Surfaces, outlines, muted white and disabled states are derived from the base palette. Red error/destructive actions (including Reset Lab) and independent semantic feedback colors are retained. The existing controller silhouette is unchanged; the Android 26+ adaptive app icon is green on charcoal. The 20 game covers are not recolored.

## Run

Open `android/` in Android Studio, sync Gradle, and run `app` on an emulator or device. Kali hosts the Python/FastAPI backend on port 8100. Configure the **reachable Kali IP**, not `localhost` of Android.

```bash
git pull origin main
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

GitHub Actions builds the debug APK and runs local JVM tests; Android instrumented tests must be run separately on an emulator/device. CI passing is not evidence of end-to-end exploitation of the educational vulnerabilities.

## Navigation

| Tab | Purpose |
| --- | --- |
| Store | 20 games, title search, offline catalog, purchased indicators |
| Library | Opens Login / local 4-digit PIN gate, then a separate Protected Library Activity with owned game keys |
| Orders | JWT-authenticated purchase history |
| Account | Sign in/out and user profile |
| Lab | Verify backend address; Reset Lab Data |

On first launch **without a saved server**, SIMA Store opens Lab Settings with an inline IP:PORT field. **Connect** checks `GET /api/games` before replacing the saved address. A failed candidate leaves the existing address unchanged. On success, Lab stays open and shows a persistent **Connection successful** confirmation; the user chooses the next tab. Subsequent launches with an already configured address open Store, even if Kali is currently offline; Store can use its local cached catalog.

Library is intentionally a protected **Activity**, not a normal embedded tab: tapping Library starts Login if needed and then a PIN setup/verification Activity. The previous tab remains selected. Canceling the gate returns to that tab; successful verification opens Protected Library. Its back button returns to the previous tab. PIN validation stays local, and the intentionally exported `ProtectedLibraryActivity` is preserved for M8.2.

## Catalog and checkout

All **20 current pixel-art game covers** are served by FastAPI from the `image` path in the existing JSON response. Android uses `GameCoverLoader` in Store, Details, Cart, Library and Activation Key; no game WebP files are packaged in the APK. The loader validates same-origin `/images/*.webp` paths, downloads asynchronously with redirects disabled, deduplicates requests, and caches by full URL in memory and persistent app-private storage. A missing image shows only a neutral placeholder. Offline mode reads previously cached images without HTTP requests; changing the backend URL uses a separate cache key. A successful catalog sync precaches all 20 covers. No backend assets or API contracts are modified.

Store uses a **single storefront platform: PS5**. There is intentionally no platform selector: Android sends `game_ids` to `POST /api/orders`, which FastAPI interprets as PS5 purchases. Other platform offers on the server are not surfaced in Android. `Purchased` is an independent ownership badge backed by authenticated API responses; server-side duplicate purchase prevention remains authoritative. Product price and currency use the API.

Offline Store search is deliberately SQL injectable for M4. Avoid modifying this mechanism accidentally. Cached catalog data is not an ownership authority; Library keys come from the encrypted per-user M10 vault.

## Lab reset

Lab > **Reset Lab Data** (red) prompts for confirmation and calls the existing lab-only endpoint. Backend reset completes first, then Android clears its PINs, encrypted licenses, catalog index/cache, local cart and session. The saved server IP/port and connection preference are preserved. The app returns to Store as Guest and reloads the demo catalog. Reset does not import old purchases.

## API contract

| Feature | Endpoint |
| --- | --- |
| Register / Login | `POST /api/auth/register`, `POST /api/auth/login` |
| Profile | `GET /api/me` |
| Games | `GET /api/games`, `GET /api/games/{id}` |
| Checkout / Orders | `POST /api/orders`, `GET /api/orders` |
| Library | `GET /api/library` |
| License validation | `POST /license-validator/api/licenses/validate` |
| Lab reset (not public Swagger) | `POST /api/lab/reset` |

Backend/OpenAPI schema is read-only for the Android developer; any requested backend modification must be specified to the backend owner. Intentional M1–M10 flaws remain part of the lab.

## Validation checklist

- First clean install: Lab opens; invalid IP rejected; unreachable candidate is not saved; a valid server displays Connected and an inline success confirmation without navigating away.
- App restart with saved server: Store opens, whether backend is online or offline.
- After syncing, all 20 backend image paths resolve independently in Store, Game Detail, Cart, Library and Activation Key; the Silent Hill f path differs from Resident Evil Requiem.
- Alice and Bob authenticate independently; purchased games are marked, cannot be repurchased, and are listed in each user's Library.
- Canceling PIN setup/verification does not open Protected Library; successful verification does.
- Library and Activation Key work from the last synchronized encrypted vault offline; previously fetched cover files display offline, and missing files show a neutral placeholder.
- Reset Lab restores backend data and clears local lab data, but retains server address and connection settings; returns to Store.
- Educational M1–M10 validation is separate from app compilation.

See [CURRENT_STATE.md](CURRENT_STATE.md) and [docs/IMPLEMENTATION_REPORT.md](docs/IMPLEMENTATION_REPORT.md).

## Connect to Server — control and verified status

Lab Settings shows two separate concepts: **Connect to Server** is the user-controlled switch (**Enabled / Disabled**), while the line below shows actual backend availability (**Connected / Disconnected / Checking…**). Connected is shown only after `GET /api/games` succeeds.

| Case | UI and behavior |
| --- | --- |
| First launch, no saved IP | Disabled / Disconnected, switch OFF; blank IP:PORT |
| Turn ON with no saved IP | Switch returns OFF; focus address and show "Configure the server first." |
| Invalid IP:PORT | Inline input error; previous address unchanged |
| Valid but unreachable new address | Inline error, new address not stored |
| Connect succeeds | Save IP, turn switch ON, display Connected and an inline success message; remain in Lab |
| Switch OFF deliberately | Disabled / Disconnected; preserve IP, session, PIN, cached catalog, encrypted M10 vault; block all ApiClient requests |
| Turn switch ON with saved IP | Checking…, switch temporarily disabled; only turn ON after successful verification |
| Reconnect fails | Disabled / Disconnected; keep IP and offline data, allow retry |
| Server unavailable while app is running | Store falls back to cached SQLite games, and reconnects when its network request later succeeds |
| Enter Lab with an address and online mode | Check reachability asynchronously; never infer Connected from an IP alone |
| Edit server IP | Verify candidate before replacing the previous working address |
| Relaunch while manually offline | Offline preference persists; no automatic connectivity probe |
| Reset Lab succeeds | Backend demo reset, local data cleared; IP and online connection retained; Store opens as Guest |

The switch controls only the SIMA Store backend, **not Wi-Fi/mobile data**. Offline Store search preserves the intentionally vulnerable local M4 SQLite implementation. Library and activation keys use the previously synchronized encrypted M10 vault. Purchases and remote license validation are unavailable offline. Reset requires a verified online connection. No backend or Swagger modifications.

### Server address (Lab)

Lab Settings shows the backend **IP address:port** directly in an editable field. Enter an address and tap **Connect**; the app probes `GET /api/games` before saving and stays in Lab Settings with a visible success confirmation. Automatic probes show only connection status, without additional success messages. Validation errors appear below the field, leaving the previous saved address intact. The first launch shows Lab without opening a dialog. The Connect to Server switch reconnects only after an explicit reachability check; a successful inline Connect also enables the client.
