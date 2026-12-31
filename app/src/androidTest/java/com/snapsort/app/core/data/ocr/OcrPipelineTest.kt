package com.snapsort.app.core.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.Screenshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.Duration.Companion.seconds

/**
 * End-to-end OCR pipeline tests on generated sample images:
 * a normal screenshot, a 1440×3200 phone screenshot, a very tall
 * 1080×9000 scrolling screenshot, and an EXIF-rotated photo.
 * Samples are drawn at runtime (Canvas) so no binary assets are
 * committed; the real ML Kit engine runs fully on-device.
 *
 * Run with `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class OcrPipelineTest {

    private lateinit var context: Context
    private lateinit var engine: MlKitOcrEngine
    private lateinit var processor: OcrProcessor
    private val tempFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        engine = MlKitOcrEngine()
        processor = OcrProcessor(
            engine = engine,
            bitmapLoader = BitmapLoader(context.contentResolver),
            ioDispatcher = Dispatchers.IO
        )
    }

    @After
    fun tearDown() {
        engine.close()
        tempFiles.forEach { it.delete() }
    }

    @Test
    fun normalImageProducesText() = runTest(timeout = 180.seconds) {
        val file = sampleImage(
            width = 1080,
            height = 1600,
            lines = listOf(
                "SnapSort OCR test" to 200f,
                "Invoice total 42 dollars" to 340f,
                "Meeting at ten thirty" to 480f
            )
        )

        val result = processor.process(screenshot(file, 1080, 1600))

        assertTrue(result.text.contains("SnapSort", ignoreCase = true))
        assertTrue(result.text.contains("Invoice", ignoreCase = true))
        assertTrue(result.lines.isNotEmpty())
        assertBoxesWithin(result, width = 1080, height = 1600)
    }

    @Test
    fun tallPhoneScreenshotReadsBottomStrip() = runTest(timeout = 180.seconds) {
        val file = sampleImage(
            width = 1440,
            height = 3200,
            lines = listOf(
                "Top of the screenshot" to 200f,
                "Bottom marker zucchini" to 3050f
            )
        )

        val result = processor.process(screenshot(file, 1440, 3200))

        val bottom = result.lines.firstOrNull {
            it.text.contains("zucchini", ignoreCase = true)
        }
        assertNotNull("bottom-strip text not recognized", bottom)
        // Proves the bottom of the image was actually sampled, not cropped.
        assertTrue(bottom!!.boundingBox.top > 2700)
        assertBoxesWithin(result, width = 1440, height = 3200)
    }

    @Test
    fun veryTallScreenshotReadsAllStripsWithinBounds() = runTest(timeout = 180.seconds) {
        val file = sampleImage(
            width = 1080,
            height = 9000,
            lines = listOf(
                "Top marker banana" to 200f,
                "Middle marker cherry" to 4500f,
                "Bottom marker zucchini" to 8800f
            )
        )

        val result = processor.process(screenshot(file, 1080, 9000))

        assertNotNull(result.lines.firstOrNull {
            it.text.contains("banana", ignoreCase = true)
        })
        assertNotNull(result.lines.firstOrNull {
            it.text.contains("cherry", ignoreCase = true)
        })
        val bottom = result.lines.firstOrNull {
            it.text.contains("zucchini", ignoreCase = true)
        }
        assertNotNull("last-strip text not recognized", bottom)
        assertTrue(bottom!!.boundingBox.top > 8400)
        assertBoxesWithin(result, width = 1080, height = 9000)
    }

    @Test
    fun rotatedImageBoxesLandInDisplayCoordinates() = runTest(timeout = 180.seconds) {
        // Stored landscape (1600x900) that displays portrait after
        // a 90 CW EXIF rotation. Text is drawn running upward in
        // stored space so it reads upright once rotated to display.
        val bitmap = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 64f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.translate(120f, 260f)
        canvas.rotate(-90f)
        canvas.drawText("Rotated", 0f, 0f, paint)

        val file = File(context.cacheDir, "ocr_rotated_${System.nanoTime()}.jpg")
        tempFiles += file
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        ExifInterface(file.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }

        val result = processor.process(screenshot(file, 1600, 900))

        val line = result.lines.firstOrNull {
            it.text.contains("rotated", ignoreCase = true)
        }
        assertNotNull("rotated text not recognized: ${result.text}", line)
        // Display space is 900x1600; the word sits top-right there.
        // Stored-space boxes would wrongly report left near 120.
        assertTrue(line!!.boundingBox.left > 400)
        assertTrue(line.boundingBox.top < 450)
        assertBoxesWithin(result, width = 900, height = 1600)
    }

    @Test
    fun failedRowsAreResetForRetry() = runTest(timeout = 60.seconds) {
        val database = Room.inMemoryDatabaseBuilder(
            context,
            SnapSortDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = database.screenshotDao()
            val entity = ScreenshotEntity(
                mediaStoreId = 7001L,
                contentUri = "content://media/external/images/media/7001",
                displayName = "Screenshot_7001.png",
                dateTakenMillis = 1_700_000_000_000L,
                dateAddedMillis = 1_700_000_000_000L,
                width = 1080,
                height = 2400,
                fileSizeBytes = 123_456L
            )
            val id = dao.insert(
                entity.copy(ocrStatus = OcrStatus.FAILED.name, ocrAttempts = 3)
            )

            dao.resetFailedToPending()

            val loaded = dao.getById(id)
            assertNotNull(loaded)
            assertTrue(loaded!!.ocrStatus == OcrStatus.PENDING.name)
            assertTrue(loaded.ocrAttempts == 0)
            val eligible = dao.getPendingOcr(
                statuses = listOf(OcrStatus.PENDING.name, OcrStatus.FAILED.name),
                maxAttempts = 3,
                limit = 10
            )
            assertTrue(eligible.any { it.id == id })
        } finally {
            database.close()
        }
    }

    /** Draws black-on-white text lines on a fresh bitmap saved as PNG in cache. */
    private fun sampleImage(
        width: Int,
        height: Int,
        lines: List<Pair<String, Float>>
    ): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 56f
            typeface = Typeface.DEFAULT_BOLD
        }
        lines.forEach { (text, baselineY) ->
            canvas.drawText(text, 48f, baselineY, paint)
        }
        val file = File(context.cacheDir, "ocr_${width}x${height}_${System.nanoTime()}.png")
        tempFiles += file
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    private fun screenshot(file: File, width: Int, height: Int): Screenshot =
        Screenshot(
            id = 1L,
            mediaStoreId = 1L,
            contentUri = Uri.fromFile(file).toString(),
            displayName = file.name,
            dateTakenMillis = 0L,
            dateAddedMillis = 0L,
            width = width,
            height = height,
            fileSizeBytes = file.length(),
            ocrStatus = OcrStatus.PENDING,
            ocrText = "",
            ocrLanguage = null,
            category = null,
            folderId = null,
            isFavorite = false,
            isArchived = false,
            scannedAtMillis = null
        )

    private fun assertBoxesWithin(result: OcrResult, width: Int, height: Int) {
        result.lines.forEach { line ->
            val b = line.boundingBox
            assertTrue(
                "box out of bounds: $b in ${width}x$height",
                b.left >= 0 && b.top >= 0 && b.right <= width &&
                    b.bottom <= height && b.left < b.right && b.top < b.bottom
            )
        }
    }
}
