# TrailLedger UI design system

TrailLedger uses a dark-first Material 3 design language implemented in `core:designsystem`. The module is inspired by public Material 3 / Compose sample patterns; it contains no copied Strava assets, private APIs, or proprietary UI code.

## Tokens

- `TrailColors`: signal orange, cyan, mint, ink surfaces, mist text, slate secondary text.
- `TrailSpacing`: 4/8/12/16/20/28 dp scale.
- `TrailRadius`: 12/16/22/28 dp card and control radii.
- `AppTypography`: bold display/headline/title and label styles for high legibility outdoors.
- `AppShapes`: shared Material 3 shape set.

## Components

- `BrandMark` — compact TL mark used in the app bar.
- `BrandHeader` — animated kicker/title/subtitle block used at the top of feature screens.
- `SectionLabel` — small uppercase section eyebrow.
- `PremiumCard` — raised card with optional accent border for the primary item in a group.
- `MetricTile` — compact numeric tile used by the live stats rail.
- `StatusPill` — explicit state indicator, e.g. `ONLINE`, `OFFLINE`, `LOCAL ONLY`.
- `PulseDot` — subtle live-recording animation.
- `PrimaryActionButton` / `SecondaryActionButton` — consistent 48 dp minimum touch targets.

## Screen patterns

### Live
- Explicit `READY`, `RECORDING`, `PAUSED`, or `RECOVERY` status banner.
- Explicit `ONLINE` / `OFFLINE` pill; offline text states that recording stays local.
- MapLibre camera with 2D/3D toggle and immediate route persistence.
- Controls keep all four recording actions reachable: Start, Pause, Lap, Resume, Finish.

### History
- Weekly summary cards with distance, activity count, and `Personal records:`.
- Local-only milestone badges derived from stored activities.
- Feed cards with sport pill, distance/pace, and timestamp.
- Detail screen with scrubbable route replay, elevation/speed/pace charts, personal bests, splits, laps, GPX/JSON export, Share, and Delete.

### Settings
- Clear separation between recording preferences and storage/privacy.
- All destructive controls require confirmation.
- Backup, Restore, Refresh, and Delete all local data remain visible with their original labels.

### Map data
- Active provider card shows attribution and license link.
- Provider terms are visible: offline download permission and background prefetch policy.
- Cache quota, expiry, Wi-Fi/charging/mobile-data controls, and retry state are exposed.

## Motion and accessibility

- Entrance animations are short and non-blocking.
- The pulse indicator is used only while actively recording.
- Minimum control height is 48 dp where practical.
- Text and icons use theme color roles; no information is conveyed by color alone.
- Required uiautomator labels are preserved in every restyle.

## Verification checklist

1. `git diff --check`, JVM unit tests, and debug APK build pass in GitHub Actions.
2. Install unsigned debug APK after uninstalling the previous debug build.
3. Smoke test Start → RECORDING → Pause → PAUSED → Resume → RECORDING → Lap → Finish → READY.
4. Confirm exactly one new History entry after a single Finish.
5. History detail: route replay, charts, splits, laps, GPX/JSON export, Share, Delete.
6. Settings: units, body weight, GPS interval, auto-pause, dark theme, backup, restore, refresh, delete-all.
7. Map data: provider switching, attribution/license, radius, quota, Wi-Fi/charging/mobile-data, download, pause, resume, verify, delete cache.
8. Notification actions: pause, resume, lap, finish.
9. Recovery after process death: Continue and Finish & save.
