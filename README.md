# SnapSort

A screenshot auto-organizer for Android. SnapSort scans screenshots on the
device, reads their text on-device, tags them, sorts them into folders, and
makes them searchable. Screenshot images and recognized text are never
uploaded.

## Current state: Phase 3 — data layer

Goal: fast, safe local storage (Room + FTS4 + DataStore), with migrations and DAO tests.

- **Tokens** (`core/ui/theme/`): electric-violet palette over warm
  off-white (light) / deep ink (dark), with a distinct color per
  category; expanded type scale; large-corner shape scale; spacing and
  elevation tokens. Dynamic color (Android 12+) is optional and on by
  default via `SnapSortTheme(useDynamicColor = ...)`.
- **Motion tokens** (`MotionTokens.kt`): one home for durations and
  spring specs (snappy / gentle / bouncy). Everything animates through
  `graphicsLayer`, never blocks input, and swaps movement for fades
  under reduced motion (setting + system animator scale).
- **Components** (`core/ui/components/`): `ScreenshotCard` (press-scale
  + haptics, staggered entrance, shared-element ready), `FolderCard`,
  `TagChip`, `SearchBar`, `PrimaryButton`, `EmptyState`,
  `ShimmerPlaceholder`, `ScanProgressRing`, `AnimatedCounter`,
  `BottomBar`.
- **Motion**: press-to-scale with haptics, staggered first-load
  entrances, animated counters, shared thumbnail→detail transition,
  predictive back (manifest callback + Navigation Compose).
- **Gallery**: debug-only component gallery (Settings → Component
  gallery in debug builds; route not registered in release), with
  Compose previews in light and dark themes.
- **Data layer**: Room v2 database (screenshots with `ocrStatus` +
  `category`, folders, tags, rules, extracted fields) with an FTS4
  index kept in sync transactionally on every write; Flow + Paging
  DAOs; repository interfaces in `domain/`, implementations in
  `core/data/`; DataStore for settings and scan progress; exported
  schemas in `app/schemas/` with a tested v1→v2 migration.

Packages: `core/` (`common`, `data`, `ui`), `domain/`, `feature/`
(`onboarding`, `home`, `folders`, `search`, `detail`, `rules`,
`paywall`, `settings`, `gallery`). Hilt DI, single activity,
edge-to-edge, system splash, type-safe navigation, sealed `UiState`
pattern, debug + R8 release build types.

WorkManager, Hilt-Work, ML Kit, and Play Billing are declared in the
version catalog and wired in later phases.

## Build

Requires JDK 17 and the Android SDK (API 35).

```bash
gradle wrapper --gradle-version 8.9   # once, if the wrapper is not present
./gradlew assembleDebug installDebug
./gradlew assembleRelease             # R8-minified release build
```

## Privacy rules (non-negotiable)

- All OCR and classification run on the device.
- No analytics, and no logs containing recognized text.
- The Room database and DataStore file are excluded from cloud backup and
  device transfer (see `backup_rules.xml` / `data_extraction_rules.xml`).
- Original screenshot files are never moved or deleted without explicit
  user confirmation.
