# SnapSort

A screenshot auto-organizer for Android. SnapSort scans screenshots on the
device, reads their text on-device, tags them, sorts them into folders, and
makes them searchable. Screenshot images and recognized text are never
uploaded.

## Current state: Phase 1 — project foundation

- Gradle Kotlin DSL with version catalog (`gradle/libs.versions.toml`)
- Kotlin + Jetpack Compose + Material 3, MVVM with unidirectional data flow
- Hilt dependency injection, Room database (with an FTS4 search table),
  DataStore preferences, Coil image loading, Navigation Compose
- Single-activity app with bottom navigation: Home, Search, Folders, Settings
- Onboarding flow, theme/reduced-motion settings, permission banner
- `minSdk 26`, `targetSdk 35`, Java/Kotlin 17

WorkManager, ML Kit text recognition, and Play Billing are declared in the
version catalog and are wired in later phases. They are intentionally not
dependencies of the Phase 1 APK yet.

## Build

Requires JDK 17 and the Android SDK (API 35).

```bash
gradle wrapper --gradle-version 8.9   # once, if the wrapper is not present
./gradlew assembleDebug
./gradlew installDebug                # with a device/emulator connected
```

## Privacy rules (non-negotiable)

- All OCR and classification run on the device.
- No analytics, and no logs containing recognized text.
- The Room database and DataStore file are excluded from cloud backup and
  device transfer (see `backup_rules.xml` / `data_extraction_rules.xml`).
- Original screenshot files are never moved or deleted without explicit
  user confirmation.
