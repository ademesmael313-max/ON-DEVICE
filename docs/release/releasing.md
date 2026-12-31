# Releasing SnapSort

## Signing

Release signing is read from `keystore.properties` in the project
root (gitignored — never commit it) when present; without it,
release builds are unsigned.

Create an upload key once:

```bash
keytool -genkeypair -v -keystore upload.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

`keystore.properties`:

```properties
storeFile=../upload.jks
storePassword=***
keyAlias=upload
keyPassword=***
```

(`storeFile` is resolved relative to the `app` module.) Back the
keystore up somewhere safe: losing it means requesting a key reset
from Google. The Play App Signing key itself is managed by Google.

## Building the release bundle

```bash
./gradlew :app:bundleRelease
# → app/build/outputs/bundle/release/app-release.aab
```

Verify the signature:

```bash
jarsigner -verify app/build/outputs/bundle/release/app-release.aab
# or inspect with bundletool / APK Analyzer in Android Studio
```

## Versioning

`versionCode` / `versionName` live in `app/build.gradle.kts`
(`defaultConfig`). Bump both for each upload; `versionName` follows
semantic versioning (`1.0.0` for the first Play release).

## Pre-upload checks

1. `./gradlew :app:testDebugUnitTest :app:lintDebug` and the CI
   instrumented suite green (see the Build workflow).
2. **16 KB page-size compliance** (required for updates from
   1 February 2027): open the release APK/AAB's `lib/` in APK
   Analyzer and confirm every arm64-v8a `.so` shows no alignment
   warnings, or run `zipalign -c -P 16 -v 4 app-release.apk`.
   ML Kit text-recognition 16.0.1 and AGP 8.13 packaging already
   comply; re-check after dependency changes.
3. Billing states verified with Play license testers
   ([play-billing-testing.md](../play-billing-testing.md)).
4. Privacy policy URL live (see
   [privacy-policy.md](privacy-policy.md) header), Data safety and
   photo-permissions declarations submitted
   ([data-safety.md](data-safety.md),
   [photo-permissions-declaration.md](photo-permissions-declaration.md)).
5. Target API 36 (Android 16) — current Play requirement for new
   apps and updates since 31 August 2026.

## Upload

Play Console → Release → Production (or Internal testing first):
upload the `.aab`, fill the listing, start with a staged rollout,
and watch Android vitals after release.
