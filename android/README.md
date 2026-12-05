# SIMA Store — Android client

SIMA Store is an intentionally vulnerable Android learning app for OWASP Mobile Top 10. The source-of-truth Android project is **this `android/` directory on `main`**, not the earlier SIMAStore.zip handoff. Java 17, XML Views, Gradle Kotlin DSL, `com.simastore`, minSdk 26, target/compile SDK 37. Currency USD; all customer-facing copy is English.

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

On first launch **without a saved server**, SIMA Store opens Lab and its server configuration dialog. **Save & Connect** checks `GET /api/games` before replacing the stored IP/port. A failed candidate leaves the dialog open and preserves the previously working address (if any). On success, it opens Store. Subsequent launches with an already configured address open Store, even if Kali is currently offline; Store can use its local cached catalog.

Library is intentionally a protected **Activity**, not a normal embedded tab: tapping Library starts Login if needed and then a PIN setup/verification Activity. The previous tab remains selected. Canceling the gate returns to that tab; successful verification opens Protected Library. Its back button returns to the previous tab. PIN validation stays local, and the intentionally exported `ProtectedLibraryActivity` is preserved for M8.2.

## Catalog and checkout

All **20 current pixel-art game covers** are bundled under `app/src/main/res/drawable-nodpi/cover_game_1001.webp` through `cover_game_1020.webp`, mapped by `CoverDrawableResolver`. They work in Store, Detail, Cart, Library and Activation Key without a cover-image network dependency. Files are mirrored from the existing `public/images/*-pixel.webp` assets; no backend image files are modified.

Store uses a **single storefront platform: PS5**. There is intentionally no platform selector: Android sends `game_ids` to `POST /api/orders`, which FastAPI interprets as PS5 purchases. Other platform offers on the server are not surfaced in Android. `Purchased` is an independent ownership badge backed by authenticated API responses; server-side duplicate purchase prevention remains authoritative. Product price and currency use the API.

Offline Store search is deliberately SQL injectable for M4. Avoid modifying this mechanism accidentally. Cached catalog data is not an ownership authority; Library keys come from the encrypted per-user M10 vault.

## Lab reset

Lab > **Reset Lab Data** (red) prompts for confirmation and calls the existing lab-only endpoint. Backend reset completes first, then Android clears its PINs, encrypted licenses, catalog index/cache, local cart, network state and session. The saved server IP/port is cleared. The app returns to Lab's empty Server input as Guest. Reset does not import old purchases.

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

- First clean install: Lab opens; invalid IP rejected; unreachable candidate is not saved; valid server opens Store.
- App restart with saved server: Store opens, whether backend is online or offline.
- All 20 IDs show the corresponding pixel-art WebP art in Store, Game Detail, Cart and Library.
- Alice and Bob authenticate independently; purchased games are marked, cannot be repurchased, and are listed in each user's Library.
- Canceling PIN setup/verification does not open Protected Library; successful verification does.
- Library and Activation Key work from the last synchronized encrypted vault offline.
- Reset Lab restores backend data, clears local data and saved server configuration, and returns to Lab.
- Educational M1–M10 validation is separate from app compilation.

See [CURRENT_STATE.md](CURRENT_STATE.md) and [docs/IMPLEMENTATION_REPORT.md](docs/IMPLEMENTATION_REPORT.md).

## Manual offline mode

Lab Settings > **Server Connection** (switch OFF, status **Disconnected**) disconnects the Android client from the backend while preserving the configured IP/port, JWT session, local PIN, encrypted M10 license vault and cached catalog. Switching it ON (status **Connected**) re-enables the app's normal online-first behavior. Explicit offline mode persists across app relaunches, and is separate from automatic network-failure fallback. Store and Game Details use their SQLite snapshots, Store's intentionally vulnerable M4 offline search still functions, and Library reads its encrypted local licenses. All outgoing ApiClient operations are blocked, including login, checkout and validator; Reset Lab Data is disabled while offline because the server reset must succeed before Android clears the local address. Connect online and synchronize data once before disconnecting to populate caches. No backend or Swagger changes.

### Server address (Lab)

Lab Settings shows the backend **IP address:port** directly in an editable field. Enter an address and tap **Connect**; the app probes `GET /api/games` before saving and then opens Store. Validation errors appear below the field, leaving the previous saved address intact. The first launch shows Lab without opening a dialog. The existing Server Connection toggle still controls manual offline mode; a successful explicit Connect re-enables the client.
