# SnapSort

A screenshot auto-organizer for Android. SnapSort scans screenshots on the
device, reads their text on-device, tags them, sorts them into folders, and
makes them searchable. Screenshot images and recognized text are never
uploaded.

## Current state: Phase 9 — Onboarding & Settings

Goal: earn trust before asking for access — a new user reaches useful results without reading instructions.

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
- **Gallery scanning**: version-aware photo permission (full /
  partial "selected photos" / denied / permanently denied),
  manufacturer screenshot-folder detection plus user-added folders
  (Settings), resumable batched WorkManager scans with progress
  notifications, a debounced MediaStore content observer, a
  periodic catch-up job, an app-open check, and deleted-file index
  cleanup (full access only). No foreground service; battery
  optimization may delay background work.

- **Onboarding**: three animated Canvas pages (chaos pile,
  on-device scanning beam, tidy folders), a plain-language
  privacy step *before* the system permission dialog, and a
  live first-scan screen where found thumbnails fly into folder
  chips — skippable to Browse at any moment.
- **Settings**: theme/motion radios, scanned-folder management,
  scan-notification toggle (honored by the scan worker), manual
  rescan, in-app privacy policy, and a confirmed delete-all-data
  (index wipe; originals untouched).
- **Search**: animated expanding bar, debounced (180ms) FTS4
  prefix search with sanitized queries, paged snippet results
  with highlighted matches, category/date/tag/has-amount filter
  chips, local recent searches with clear, and OCR line-box
  highlighting on the detail image. FTS answers in single-digit
  ms at 5,000 rows — well under the 200ms budget.
- **Home / Folders / Detail**: greeting + scan-progress ring +
  animated category cards and a paged Recent grid; folder pages
  with sticky date headers, sort/filter, long-press multi-select
  and an animated action bar; details with shared-element hero,
  pinch/double-tap zoom, swipe between neighbours, and a bottom
  sheet (extracted fields with one-tap copy/maps/link, tags, full
  text with search highlighting). Paged, saveable-state grids
  keep 5,000-item scrolling smooth and rotation in place.
- **Classification & extraction**: weighted rule-based classifier
  (editable per-language/region keyword assets in
  `assets/keywords/`, merged by locale) with confidence scores —
  low confidence files to the virtual *Needs review* folder, never
  a guessed category. Amounts/currencies, dates, transaction IDs,
  phone numbers, URLs, and addresses are extracted into
  `extracted_fields`. User corrections are flagged and always win,
  surviving rescans and re-OCR. Folders are virtual (database
  only); original files stay where they are.
- **OCR pipeline**: `OcrEngine` interface with an ML Kit (bundled,
  fully on-device) implementation; safe downsampling, overlapping
  tiles for very tall screenshots with merged/deduped lines; a
  newest-first queue with limited concurrency (2), persisted retry
  attempts and exponential backoff, permanent-failure marking, and
  low-battery/low-storage pausing; OCR text + line bounding boxes
  persisted (schema v3) for search highlighting.

Packages: `core/` (`common`, `data`, `ui`), `domain/`, `feature/`
(`onboarding`, `home`, `folders`, `search`, `detail`, `rules`,
`paywall`, `settings`, `gallery`). Hilt DI, single activity,
edge-to-edge, system splash, type-safe navigation, sealed `UiState`
pattern, debug + R8 release build types.

Play Billing is declared in the version catalog and wired in the
Pro phase. ML Kit Text Recognition (bundled model) is wired here.

## Build

Requires JDK 17 and the Android SDK with platform 35 installed
(Android Studio: SDK Manager → Android 15 / API 35; Settings →
Build Tools → Gradle → Gradle JDK = JDK 17). The Gradle 8.9
wrapper is committed, so no local Gradle install is needed —
the first run downloads the Gradle distribution and dependencies
(needs network once). Android Studio locates the SDK via
`local.properties` (`sdk.dir=...`, machine-specific, never
committed); on the command line set `ANDROID_HOME` instead.

```bash
./gradlew assembleDebug installDebug
./gradlew assembleRelease             # R8-minified release build
```

The first successful build generates the Room schema JSON files
under `app/schemas/` — commit them; the migration tests read them.

The Gradle daemon JVM is pinned to JDK 17 in
`gradle/daemon-jvm.properties` (Gradle 8.9 cannot run on newer
JVMs such as 25); a matching JDK is auto-detected or, via the
Foojay resolver in `settings.gradle.kts`, auto-downloaded on
first sync. If Android Studio still reports an incompatible
Gradle JVM, click its "Apply compatible Gradle JDK configuration
and sync" action, or set Settings → Build Tools → Gradle →
Gradle JDK to 17.

Note: the daemon-JVM pin applies to command-line `gradlew`
runs; Android Studio's explicitly selected Gradle JDK takes
precedence during IDE sync, so set that selection to 17 (or
the embedded JBR, 21) there. On JDK 25 the build scripts
cannot even be evaluated — Gradle 8.9's embedded Kotlin
compiler dies with `IllegalArgumentException: 25.0.4.1` from
`JavaVersion.parse` while compiling `settings.gradle.kts`.
Do not run the `wrapper` task to fix this (the 8.9 wrapper is
committed); if Android Studio regenerated it locally, revert
with `git checkout -- gradle/wrapper gradlew gradlew.bat`.

If a build fails, re-run with `--stacktrace` (or copy the
"What went wrong" section plus the first error lines above
Gradle's generic "Try:" footer) — that top section names the
failing task and cause. Most first-sync failures are a missing
API 35 platform or a JDK other than 17 selected in Android Studio.

## Privacy rules (non-negotiable)

- All OCR and classification run on the device.
- No analytics, and no logs containing recognized text.
- The Room database and DataStore file are excluded from cloud backup and
  device transfer (see `backup_rules.xml` / `data_extraction_rules.xml`).
- Original screenshot files are never moved or deleted without explicit
  user confirmation.
