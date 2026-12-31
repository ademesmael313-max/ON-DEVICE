package com.snapsort.app.core.data.ocr

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.googlecode.tesseract.android.TessBaseAPI
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * SPIKE ONLY — Phase 5 (Amharic OCR) benchmark harness.
 *
 * Runs Tesseract via Tesseract4Android (`amh+eng` trained data)
 * over real screenshots pushed to the device and reports
 * per-image recognition time and character error rate (CER, when
 * a ground-truth sidecar exists) into `ocr_spike/results.tsv`,
 * also printed to Logcat under [TAG]. Recognized text per image
 * is written to `ocr_spike/recognized/<name>.txt` for diffing.
 *
 * Results live in the app-specific external files dir, e.g.
 * `/sdcard/Android/data/com.snapsort.app.debug/files/ocr_spike/`
 * (debug build) — pull them with `adb pull`. See
 * `docs/amharic-ocr-spike.md` for the full runbook.
 *
 * Nothing here ships in the app APK: the Tesseract dependency is
 * `androidTestImplementation` only, and no production code
 * references it. Required device layout:
 *   ocr_spike/tessdata/{amh,eng}.traineddata
 *   ocr_spike/images/<name>.{png,jpg,jpeg,webp}
 *   ocr_spike/images/<name>.txt   (optional ground truth)
 */
@RunWith(AndroidJUnit4::class)
class TesseractSpikeTest {

    @Test
    fun benchmarkAmhEngOnRealScreenshots() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val spikeDir = context.getExternalFilesDir("ocr_spike")
            ?: throw AssertionError("getExternalFilesDir(\"ocr_spike\") unavailable")
        val tessdataDir = File(spikeDir, "tessdata")
        val imagesDir = File(spikeDir, "images")
        val recognizedDir = File(spikeDir, "recognized").apply { mkdirs() }

        for (lang in listOf("amh", "eng")) {
            val data = File(tessdataDir, "$lang.traineddata")
            if (!data.isFile) {
                fail(
                    "Missing ${data.absolutePath} — push tessdata_fast " +
                        "traineddata there first (see docs/amharic-ocr-spike.md)."
                )
            }
        }
        val images = imagesDir.listFiles()
            ?.filter { it.extension.lowercase() in IMAGE_EXTENSIONS }
            ?.sortedBy { it.name }
            .orEmpty()
        if (images.isEmpty()) {
            fail(
                "No ${IMAGE_EXTENSIONS} images in ${imagesDir.absolutePath} — " +
                    "push ~30 real screenshots there first (see runbook)."
            )
        }

        val api = TessBaseAPI()
        try {
            val initStart = System.nanoTime()
            // dataPath is the PARENT of tessdata/; tessdata_fast
            // models require the LSTM-only engine mode.
            val initialized = api.init(
                spikeDir.absolutePath,
                "amh+eng",
                TessBaseAPI.OEM_LSTM_ONLY
            )
            val initMs = (System.nanoTime() - initStart) / 1_000_000
            assertTrue(
                "TessBaseAPI.init(amh+eng) failed — check traineddata " +
                    "files are in ${tessdataDir.absolutePath}",
                initialized
            )
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)

            val report = StringBuilder()
            report.append("image\trecognize_ms\toutput_chars\tcer\tground_truth\n")

            val times = mutableListOf<Long>()
            val cers = mutableListOf<Double>()
            var failures = 0

            for (image in images) {
                val bitmap = BitmapFactory.decodeFile(image.absolutePath)
                if (bitmap == null) {
                    failures++
                    report.append("${image.name}\t-1\t0\t-\tdecode_failed\n")
                    continue
                }
                try {
                    val start = System.nanoTime()
                    api.setImage(bitmap)
                    val text = api.getUTF8Text() ?: ""
                    val ms = (System.nanoTime() - start) / 1_000_000
                    times += ms

                    File(recognizedDir, "${image.nameWithoutExtension}.txt")
                        .writeText(text)

                    val truthFile = File(imagesDir, "${image.nameWithoutExtension}.txt")
                    val cerValue: Double? = if (truthFile.isFile) {
                        cer(normalize(truthFile.readText()), normalize(text))
                    } else {
                        null
                    }
                    cerValue?.let { cers += it }

                    report.append(
                        "${image.name}\t$ms\t${text.length}\t" +
                            (cerValue?.let { "%.3f".format(it) } ?: "-") + "\t" +
                            (if (truthFile.isFile) "yes" else "no") + "\n"
                    )
                } finally {
                    bitmap.recycle()
                }
            }

            val sortedTimes = times.sorted()
            val summary = buildString {
                append("# images=${images.size} failures=$failures\n")
                append("# init_ms=$initMs\n")
                append("# mean_ms=${times.averageOrZero()}\n")
                append("# median_ms=${percentile(sortedTimes, 50)}\n")
                append("# p95_ms=${percentile(sortedTimes, 95)}\n")
                if (cers.isNotEmpty()) {
                    append(
                        "# cer_mean=${"%.3f".format(cers.average())} " +
                            "cer_images=${cers.size}\n"
                    )
                } else {
                    append("# cer_mean=- (no ground truth sidecars)\n")
                }
            }
            report.append(summary)
            File(spikeDir, "results.tsv").writeText(report.toString())
            Log.i(TAG, "Phase 5 spike results:\n$report")
        } finally {
            runCatching { api.recycle() }
        }
    }

    private fun normalize(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    /** Character error rate: Levenshtein distance / truth length. */
    private fun cer(truth: String, hypothesis: String): Double? {
        if (truth.isEmpty()) return null
        return editDistance(truth, hypothesis).toDouble() / truth.length
    }

    private fun editDistance(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    private fun percentile(sorted: List<Long>, percent: Int): Long {
        if (sorted.isEmpty()) return 0
        val index = (percent / 100.0 * sorted.size).toInt()
        return sorted[index.coerceIn(0, sorted.lastIndex)]
    }

    private fun List<Long>.averageOrZero(): Long =
        if (isEmpty()) 0 else sum() / size

    companion object {
        private const val TAG = "TesseractSpike"

        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
    }
}
