# M4 — Android local SQLite Injection (SIMA Store)

> **Legacy documentation:** This file describes the original M4 laboratory in the Library search before Protected Library became PIN-gated. That SQL query is preserved as a legacy demonstration, but it is **not** the new independent M4 entry point. **For the current M4 challenge use Store → Search games while offline**, backed by SQLite `games_catalog` in `sima_local.db` v3. It uses the five-column payload `' UNION SELECT -1,pin_hash,0,'USD','' FROM pin_security WHERE user_id = 101 -- ` and requires no PIN verification. Full current instructions: [WALKTHROUGH.md → M4](../WALKTHROUGH.md). The old six-column payload below is specific to `library_index` and must not be pasted into Store Search games.

**Status:** implemented in Android source; not yet instrumented or verified in a built APK.

## Legitimate design

- Store catalogue and price/availability remain server-based (`GET /api/games`).
- Library / purchased games use a metadata-only SQLite index `library_index`, refreshed after a successful `GET /api/library`.
- The authoritative copy of offline activation keys remains in M10's encrypted `licenses_<user_id>.json`; the SQLite index contains **no** activation keys.
- The library searches its local index both with connectivity and offline, ordered by `purchased_at DESC, order_id DESC, game_id DESC` (most recent purchases first); each purchased-game card shows the formatted backend `purchased_at` date; a non-fatal API error shows the last synchronized index and an offline notice. Purchases and online license validation still require backend.
- SQLite is `sima_local.db`, upgraded non-destructively from v1 to v2; existing `pin_security` entries and PINs remain intact. The user_id scopes ordinary indexing and synchronization.
- Index schema: `library_index(user_id,game_id,title,platform,image,order_id,purchased_at)`. The local vault is read on first run after upgrade to rebuild missing index.

## Deliberately vulnerable input

View: `Biblioteca` search box (after at least one legitimate sync). Query executed by `LibraryIndexStore.search`:

```sql
SELECT game_id, title, platform, image, order_id, purchased_at
FROM library_index
WHERE user_id = 101 AND title LIKE '%<search term>%'
ORDER BY purchased_at DESC, order_id DESC, game_id DESC
```

**M4 defect:** `<search term>` is concatenated directly into the SQL string and executed with `rawQuery(sql,null)`, rather than being parameterized. SQL results are displayed by the normal library adapter; synthetic negative game IDs are data-only rows without the «View key» button.

## Preconditions / lab preparation

1. Install Android client with backend online (port 8100), sign in as Alice (ID 101).
2. Complete legitimate PIN setup (four digits, for example 1234), creating the `pin_security` record. **No M3 brute force is required.**
3. Visit `Biblioteca` online once to synchronize actual purchases/metadata.
4. Type a normal game title into search, verify usual filtered results.
5. Optionally switch offline. The search remains local even while network is available.

## Demonstration / proof of objective

Insert the following **literal** search query into the library search field:

```sql
' UNION SELECT -1,pin_hash,'PIN hash','',0,'' FROM pin_security WHERE user_id = 101 -- 
```

The leading single quote closes the title LIKE string. SQLite processes the UNION with six compatible output columns, and the trailing `-- ` comments the remaining `%' ORDER BY...`. The returned **PIN hash** appears in the library results as the title of a data-only row labeled `PIN hash`. The key is not returned or cracked, the PIN verifier is not modified, and no backend SQL endpoint is involved.

**Validation:** compare the displayed value with the local `pin_security.pin_hash` (SHA-256 hex) for the demo user. Confirm ordinary queries return only purchased games; nonsensical text returns an empty-state prompt; malformed SQL shows a local search error without crashing the UI. Reboot the app, ensure offline search still works, and ensure existing PIN can still unlock M10-backed licenses.

## Scenarios kept separate

- **M3:** independently guesses a four-digit PIN via UI attempts.
- **M4:** leaks only the local hash via an injected search query.
- **M8.2:** exported Activity bypasses the PIN check but reads only the logged-in user's synced vault.
- **M9:** JWT remains unchanged in SharedPreferences.
- **M10:** encrypted JSON stores all activation keys; the SQLite index never contains plaintext license_key.
- Neither backend nor Swagger changes. Do not convert M4's raw query into parameterized SQL during incidental refactoring; it is deliberate in this training lab.

**Remaining verification:** Android Studio Gradle build, on-device SQLite migration, ADB/Genymotion reproduction, and regression checks with Alice/Bob and disconnected device.
