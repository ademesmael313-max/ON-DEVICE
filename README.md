# SnapSort

[![Build](https://github.com/ademesmael313-max/ON-DEVICE/actions/workflows/build.yml/badge.svg)](https://github.com/ademesmael313-max/ON-DEVICE/actions/workflows/build.yml)

A screenshot auto-organizer for Android. SnapSort scans your screenshots,
reads their text **entirely on-device**, and sorts them into folders you can
search by any word inside them. No image or recognized text ever leaves the
phone — there is no server, no account, and no analytics.

## Features

- **On-device OCR** — ML Kit text recognition with tiling for long
  screenshots, bounded retries, and recovery of stuck jobs.
- **Automatic filing** — a keyword classifier sorts screenshots into built-in
  folders (Receipts, Addresses, Transfers, Chats, Codes and tickets, Notes,
  Other, Needs review) and extracts amounts, dates, codes, and phone numbers.
  Low-confidence results go to Needs review instead of being guessed.
- **Search** — FTS5 prefix search over recognized text with category, date,
  tag, and amount filters, recent searches, snippet highlighting, and OCR
  line boxes on the detail image.
- **Auto-sort rules (Pro)** — priority-ordered rules
  (`text contains …` / `amount above …` → move to folder, add tag, or mark
  favorite) with a live match preview and apply-to-existing with one-level
  undo. User corrections always win over rules and the classifier.
- **PDF export (Pro)** — export selected screenshots as one PDF, with their
  recognized text included, via the system share sheet.
- **SnapSort Pro** — a monthly Google Play subscription. The price is read
  from Play (never hardcoded). If Pro ends, nothing is deleted: rules simply
  pause and resume on re-subscribe.
- **Scanning** — version-aware photo permission (full / selected photos /
  denied), screenshot-folder detection plus custom folders, resumable
  WorkManager scans with progress notifications, a MediaStore observer, and
  a content-trigger job so new screenshots are indexed even between launches.
  Original files are never moved or deleted — folders are virtual.
- **Onboarding & settings** — a short trust-first onboarding (privacy
  explained *before* the system permission dialog, live first scan), theme
  and reduced-motion controls, scan management, an in-app privacy policy,
  and a confirmed delete-all-data (index wipe; originals untouched).

## Privacy model

All scanning, OCR, classification, and search run locally. Subscription
status comes from Google Play Billing; SnapSort never sees payment details.
See [docs/release/privacy-policy.md](docs/release/privacy-policy.md).

## Building

Requires JDK 17 and Android SDK 37.1 (compile) / 36 (target; Android Studio's bundled JBR works;
Gradle also auto-provisions a JDK 17 toolchain via the Foojay resolver).

```bash
./gradlew :app:assembleDebug     # debug APK (applicationId …debug)
./gradlew :app:testDebugUnitTest # JVM unit tests
./gradlew :app:connectedDebugAndroidTest # instrumented tests (device/emulator)
./gradlew :app:bundleRelease     # signed release bundle (needs keystore.properties)
```

Every pull request is built and tested by GitHub Actions
([.github/workflows/build.yml](.github/workflows/build.yml)): debug/release
builds, unit tests, lint, and the instrumented suite on emulators spanning
API 26 (Android 8), 33 (Android 13), 34 (Android 14), and 36 (latest).

Macrobenchmarks (5,000-screenshot library) and Baseline Profile generation
live in the `:benchmark` module — see
[docs/release/benchmarking.md](docs/release/benchmarking.md).

## Releasing

Signing, versioning, the 16 KB page-size check, and Play Console steps
(privacy policy URL, Data safety, photo-permissions declaration) are in
[docs/release/releasing.md](docs/release/releasing.md).

## Project layout

- `app/src/main/java/com/snapsort/app/domain/` — models, repository
  interfaces, classifier/rule-engine contracts
- `app/src/main/java/com/snapsort/app/core/data/` — Room, OCR queue,
  scanner, classification, rules, billing, PDF export implementations
- `app/src/main/java/com/snapsort/app/feature/` — one package per screen
  (home, search, folders, detail, rules, settings, paywall, onboarding)
- `app/src/main/java/com/snapsort/app/core/ui/` — theme tokens and shared
  components
- `app/schemas/` — exported Room schemas driving migration tests
- `benchmark/` — macrobenchmarks + Baseline Profile generator
- `docs/` — spike notes, billing test runbook, release documents
