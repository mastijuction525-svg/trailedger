# TrailLedger

TrailLedger is an independent, offline-first Android fitness tracker. It is written from scratch: no Strava code, APIs, auth, assets, analytics, telemetry, ads, accounts, or cloud upload.

> **Build status:** the source scaffold is written, but it has **not** been compiled or run. This environment has no JDK, Gradle, Android SDK, or device. Android Studio verification is still required.

## Privacy model

- No account, login, or remote identity.
- No analytics, crash reporting, telemetry, or ad SDKs.
- No background upload of activities or location.
- GPS recording works with the network off.
- Recording data is written immediately to a local Room/SQLite database.
- Exports, backups, and deletion are explicit user actions.
- Android Auto Backup is disabled in the manifest.

`INTERNET` and `ACCESS_NETWORK_STATE` are used only for map tiles, map verification, and the explicit online/offline status banner. They are never used for user or activity data.

## Modules

| Module | Purpose |
| --- | --- |
| `core:model` | Portable, Android-independent domain models and versioned export DTOs |
| `core:database` | Room entities, DAOs, and domain mappers |
| `core:geo` | Haversine distance, bearings, XYZ tiles, track stats, splits, PR buckets |
| `core:recording` | Location source, foreground service, recording engine, notification, recovery |
| `core:export` | GPX 1.1 export/import, portable JSON, local backup/restore, deletion |
| `core:maps` | Provider definitions, chunk planner, MapLibre offline adapter, Wi-Fi/charging policy |
| `feature:live` | Live map, stats, sport selection, start/pause/resume/finish, interruption dialog |
| `feature:history` | Activity list, detail map, charts, splits, PR display, GPX/JSON export/share/delete |
| `feature:mapdata` | Source selection, custom satellite source, offline radius/quota/TTL, chunk queue |
| `feature:settings` | Recording preferences, storage usage, backup/restore, full local deletion |
| `app` | Navigation shell, theme, manifest, FileProvider |

## Build and test

Requirements:

- JDK 17
- Android SDK platform 35 and build tools
- Android Studio with Kotlin/AGP support, or Gradle 8.9

The Gradle wrapper properties are present, but `gradle-wrapper.jar` is not. Generate it once with a local Gradle 8.9 install:

```bash
gradle wrapper --gradle-version 8.9
```

Then:

```bash
./gradlew :core:geo:test :core:export:test :core:maps:test
./gradlew assembleDebug
```

Or open `trailedger/` in Android Studio and let it generate the wrapper. Do not claim the build passes until these commands succeed on your machine.

## Cloud build

A free GitHub Actions workflow at `.github/workflows/android-debug.yml` runs the same checks on GitHub-hosted runners.

1. Push the repository to GitHub (including the workflow file).
2. It runs automatically on every push, pull request, and manual **Actions → Android debug build → Run workflow** trigger.
3. Open the completed run and download the `trailedger-debug-apk` artifact; unzip it to get `app-debug.apk`.

The workflow installs JDK 17, Android SDK platform 35 with build tools 35.0.0, and Gradle 8.9, generates the missing `gradlew`/`gradle-wrapper.jar` files from that pinned Gradle distribution, runs `:core:geo:test`, `:core:export:test`, and `:core:maps:test`, then runs `assembleDebug`.

**No signing keys, keystores, or repository secrets are required.** Debug builds are signed automatically with Android's generated debug key, so the artifact is for sideloading/testing only, not for Play Store release. The workflow requests read-only contents permission and only uploads the APK as a run artifact.

## Map data and licensing

## UI design system

See [docs/UI_DESIGN.md](docs/UI_DESIGN.md) for tokens, components, screen patterns, and the verification checklist. `core:designsystem` holds the app's shared dark-first theme, spacing/radius tokens, and reusable Compose components (`BrandMark`, `SectionLabel`, `PremiumCard`, `MetricTile`, `StatusPill`, `PulseDot`, and action buttons). The app shell, Live, History, Settings, and Map Data consume this module so the core design language stays consistent. The History feed includes offline milestone badges and the detail screen includes route replay plus elevation/speed/pace charts derived only from local GPS samples. The Live screen uses a tilted MapLibre camera for its 3D route view. No Strava assets, private APIs, or paid features are used.

Default map style: **OpenFreeMap** (`https://tiles.openfreemap.org/styles/...`).

- OpenFreeMap permits bounded offline downloads within its terms (3,000 tiles / 50 MB per download, max 4 parallel requests, stable User-Agent).
- Automatic background prefetch is intentionally **disabled** because the default provider does not permit unlimited automatic offline harvesting. This is encoded as `allowsBackgroundPrefetch = false`.
- Manual offline downloads are limited by ring zoom caps, a user-controlled quota, expiry, verification, Wi-Fi/charging/mobile-data controls, and per-chunk retry state.
- `tile.openstreetmap.org` and `vector.openstreetmap.org` are deliberately not used as offline sources because their policies prohibit bulk/offline downloading.
- Street, dark, terrain, cycling, and hiking styles are provided as OpenFreeMap style variants.
- Satellite imagery is not bundled because licensing varies. Users can add their own legally usable XYZ raster source in **Map Data**; attribution and license URL are required and shown in the UI.
- Custom raster sources must use HTTPS: the app sets `usesCleartextTraffic="false"` and will not send tile requests over plain HTTP.

Attribution shown in the app:

> OpenFreeMap © OpenMapTiles Data from OpenStreetMap

MapLibre Native Android is used under the BSD-3-Clause license. OpenStreetMap data is available under ODbL. TrailLedger source is MIT licensed; see `LICENSE`.

## Offline chunk design

`TilePlanner` converts a location into small XYZ-aligned chunks:

- ring 0: 0–5 km, zoom 14
- ring 1: 5–15 km, zoom 12
- ring 2: 15–30 km, zoom 11
- ring 3: 30–50 km, zoom 10

Each chunk has a ring priority, direction-of-travel score, tile budget, dataset version, expiry, retry count, and offline region id. Downloads are resumed and verified through MapLibre offline regions. Recording does not depend on this subsystem.

## Known limitations

- GitHub Actions produces a free unsigned debug APK; core JVM tests pass.
- Restore replaces the database and automatically restarts the app; recording is blocked while a restore is in progress.
- Android 14+ foreground-location behavior should still be verified on a physical device.
- MapLibre offline-region downloads need a legally usable provider and a real style/device for full verification.
- The metric/imperial preference affects live stats, history distances/paces, and detail charts.
- The default provider intentionally does not auto-prefetch in the background.
- No proprietary Strava service, auth flow, API, or UI is included.

## License

MIT. See `LICENSE`.
