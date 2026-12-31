# Phase 5 spike: Amharic OCR (Tesseract benchmark)

**Status: harness ready, measurements pending a device run.**
Nothing in this spike touches production OCR/search code. Steps
2–5 of the phase (second `OcrEngine`, language setting, re-read
offer, search/amount fixes) start only after the results below
are reviewed and accepted.

## Wrapper choice

- **Tesseract4Android** (`cz.adaptech.tesseract4android`) —
  maintained rewrite of tess-two (CMake build, current Android
  Studio, Tesseract 5.5.x, Apache-2.0); the upstream tess-two
  project itself is unmaintained and points here.
- Two variants exist: standard (single-threaded) and OpenMP
  (multi-threaded). The spike uses the standard variant; the
  final choice depends on measured speed (our pipeline may run
  two strips concurrently, and `TessBaseAPI` is not thread-safe:
  one instance per worker thread either way).
- Trained data: `amh.traineddata` + `eng.traineddata` from
  [tesseract-ocr/tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast)
  (LSTM integer models, best size/speed trade-off; engine mode
  must be LSTM-only with these files).

## What the spike changes

- `settings.gradle.kts`: JitPack repository (spike-only dep).
- `gradle/libs.versions.toml`: `tesseract4android 4.9.0`.
- `app/build.gradle.kts`: `androidTestImplementation` only —
  the app APK is unchanged.
- `TesseractSpikeTest`: reads screenshots from the device,
  runs `amh+eng`, writes `results.tsv` (per-image ms + CER) and
  `recognized/<name>.txt` outputs.

## Run it (device or emulator)

1. Prepare samples on your machine:
   - ~30 real screenshots (mixed Amharic, English, bilingual).
   - Optional but recommended: a `<name>.txt` ground-truth
     sidecar next to each image you want scored (plain text of
     what the screenshot says). CER is computed only where a
     sidecar exists.
   - `amh.traineddata`, `eng.traineddata` (and `osd.traineddata`
     if you like) from tessdata_fast.
2. Push to the app-specific dir (debug build suffix `.debug`;
   use your build's applicationId if different):

   ```bash
   adb shell mkdir -p /sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/images
   adb shell mkdir -p /sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/tessdata
   adb push ./my-images/. /sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/images/
   adb push amh.traineddata eng.traineddata osd.traineddata /sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/tessdata/
   ```

3. Run the benchmark:

   ```bash
   ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.snapsort.app.core.data.ocr.TesseractSpikeTest
   ```

4. APK-size measurement (integration cost): temporarily move
   the dependency from `androidTestImplementation` to
   `implementation` in `app/build.gradle.kts`, run
   `./gradlew assembleDebug`, and compare the APK size against
   the current build. (Trained data shipped as assets would add
   roughly the sum of the `.traineddata` files on top.)
5. Pull results and send them back:

   ```bash
   adb pull /sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/results.tsv .
   adb pull /sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/recognized ./recognized
   ```

## Results (fill in after the run)

| Device | Images | Init (s) | Mean ms/img | Median | p95 | CER (scored subset) | Failures | APK delta |
| ------ | ------ | -------- | ----------- | ------ | --- | ------------------- | -------- | --------- |
|        |        |          |             |        |     |                     |          |           |

Decision needed from these numbers: accuracy threshold met?
Speed acceptable next to ML Kit (which reads no Amharic at
all)? APK growth (native libs ×ABIs + trained data) acceptable?

## Static pre-checks for step 5 (code reading, confirm on device)

- **Search / Ethiopic punctuation**: FTS5 `unicode61` indexes
  Ethiopic letters fine, and `buildFtsQuery` keeps any token
  containing a letter/digit (Ethiopic letters qualify). But a
  token with trailing Ethiopic punctuation (e.g. `ሰላም፡`, ፤ ፥)
  passes through raw into the MATCH term. Recommended fix when
  step 5 lands: trim non-letter/digit edges in `buildFtsQuery`
  and add `FtsQueryTest` cases for ፣ ፤ ፥ ፡.
- **ብር amounts**: `ብር 5000` is handled (`SYMBOL_AMOUNT` maps
  ብር → ETB) and `ወጪ` is already a label. But `5000 ብር`
  likely fails: `CODE_AFTER_AMOUNT` ends with `\b`, and Java
  regex word boundaries are ASCII-only by default, so Ethiopic
  letters behave as non-word characters. Verify with a
  `FieldExtractorTest` case; probable fix is an explicit ብር
  alternative without the trailing `\b` (or Unicode-aware
  boundaries).
- **Classification**: the keyword classifier is English-centric;
  Amharic OCR text will mostly land in Needs review until
  Amharic keywords/rules are added (part of step 2+).
