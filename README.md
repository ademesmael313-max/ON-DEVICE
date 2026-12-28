# SnapSort

A screenshot auto-organizer for Android. SnapSort scans screenshots on the
device, reads their text on-device, tags them, sorts them into folders, and
makes them searchable. Screenshot images and recognized text are never
uploaded.

## Current state: Phase 1 — foundation

Goal: a clean, runnable skeleton. Every feature screen is reachable.

- Gradle Kotlin DSL with version catalog (`gradle/libs.versions.toml`)
  covering the whole stack (Compose/Material 3, Hilt, Room, DataStore,
  Navigation Compose, Coil, WorkManager, ML Kit, Play Billing).
  WorkManager, Hilt-Work, ML Kit, and Billing are wired in later phases.
- Packages: `core/` (`common`, `data`, `ui`), `domain/`, and `feature/`
  (`onboarding`, `home`, `folders`, `search`, `detail`, `rules`,
  `paywall`, `settings`).
- Hilt DI, single `MainActivity`, edge-to-edge, system splash screen.
- Type-safe Navigation Compose: `@Serializable` destinations in
  `navigation/Destinations.kt`, no route strings.
- Sealed `UiState` pattern (`Loading` / `Content` / `Empty` / `Error`)
  in `core/ui/UiState.kt`, demonstrated end-to-end by `HomeViewModel`.
- Debug build type (debuggable, no shrink) and release build type with
  R8 (`isMinifyEnabled`) + resource shrinking.
- `minSdk 26`, `targetSdk 35`, Java/Kotlin 17.

## Build

Requires JDK 17 and the Android SDK (API 35).

```bash
gradle wrapper --gradle-version 8.9   # once, if the wrapper is not present
./gradlew assembleDebug
./gradlew installDebug                # with a device/emulator connected
./gradlew assembleRelease             # R8-minified release APK/AAB path
```

## Privacy rules (non-negotiable)

- All OCR and classification run on the device.
- No analytics, and no logs containing recognized text.
- The Room database and DataStore file are excluded from cloud backup and
  device transfer (see `backup_rules.xml` / `data_extraction_rules.xml`).
- Original screenshot files are never moved or deleted without explicit
  user confirmation.
