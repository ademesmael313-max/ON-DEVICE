# Benchmarks and Baseline Profiles

Macrobenchmarks live in the `:benchmark` module
(`StartupBenchmark`, `ScrollBenchmark`); Baseline Profile
generation is driven by `BaselineProfileGenerator` via the
androidx.baselineprofile plugin. Both target the `benchmarkRelease`
variant the plugin creates in `:app` (profileable, debug-signed,
R8 off for generation; the shipped release rewrites profile rules
through R8 automatically).

## Seed 5,000 screenshots

Benchmarks are only representative with a realistic library.
Generate screenshots and push them to the device:

```bash
pip install Pillow
python3 scripts/generate_screenshots.py --count 5000 --out ./seeded
adb push ./seeded/. /sdcard/DCIM/Screenshots/
```

Then open SnapSort once, grant photo access, complete onboarding,
and let the first scan + OCR finish (a few minutes for 5,000 small
images on a real phone). The scroll benchmarks assume this state.

## Run benchmarks (real device, API 28+)

```bash
./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest
```

Reports land in
`benchmark/build/outputs/connected_android_test_additional_output/`
(JSON + HTML). Emulator numbers are not meaningful for frame
timing; use hardware.

## Generate and commit a Baseline Profile

```bash
./gradlew :app:generateBaselineProfile
```

This builds the `benchmarkRelease` variant, runs
`BaselineProfileGenerator` on a connected device, and writes the
merged profile to `app/src/main/generated/baselineProfiles/`
(`mergeIntoMain = true`, `saveInSrc = true` in `app/build.gradle.kts`).
Commit the generated files; `app:assembleRelease` then compiles
them into the APK, and ProfileInstaller installs them on first
launch. Regenerate after major navigation/startup changes.
