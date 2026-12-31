package com.snapsort.app.core.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.domain.model.Screenshot
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

/**
 * Renders selected screenshots into a single shareable PDF with
 * [PdfDocument]: one A4 page per screenshot, image fitted to the
 * page, recognized text laid out below it when requested.
 *
 * Text uses [StaticLayout] (full shaping pipeline) with a
 * typeface resolved for Ethiopic coverage: the system Noto
 * Ethiopic font when present, else the platform default whose
 * font fallback covers Ethiopic on modern Android.
 *
 * Output lands in `cacheDir/exports/` for FileProvider sharing;
 * originals are only read, never modified. Image decoding is
 * sampled to bounded dimensions so large selections stay within
 * memory; EXIF rotation is applied so photos display upright.
 */
class PdfExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun export(screenshots: List<Screenshot>, includeText: Boolean): File =
        withContext(ioDispatcher) {
            check(screenshots.isNotEmpty()) { "Nothing to export" }

            val document = PdfDocument()
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = resolveTextTypeface()
                textSize = TEXT_SIZE_PX
                color = Color.BLACK
            }
            try {
                screenshots.forEachIndexed { index, screenshot ->
                    val carryingText = includeText && screenshot.ocrText.isNotBlank()
                    val pageInfo = PdfDocument.PageInfo.Builder(
                        PAGE_WIDTH, PAGE_HEIGHT, index + 1
                    ).create()
                    val page = document.startPage(pageInfo)
                    try {
                        val canvas = page.canvas
                        var textTop = MARGIN_PX.toFloat()

                        val bitmap = decodeSampled(screenshot.contentUri)
                        if (bitmap != null) {
                            try {
                                val availableHeight =
                                    if (carryingText) {
                                        (PAGE_HEIGHT - 2 * MARGIN_PX - TEXT_AREA_PX).toFloat()
                                    } else {
                                        (PAGE_HEIGHT - 2 * MARGIN_PX).toFloat()
                                    }
                                val scale = minOf(
                                    (PAGE_WIDTH - 2 * MARGIN_PX).toFloat() / bitmap.width,
                                    availableHeight / bitmap.height
                                ).coerceAtMost(1f)
                                val destWidth = bitmap.width * scale
                                val destHeight = bitmap.height * scale
                                val left = (PAGE_WIDTH - destWidth) / 2f
                                val dest = RectF(
                                    left,
                                    MARGIN_PX.toFloat(),
                                    left + destWidth,
                                    MARGIN_PX + destHeight
                                )
                                canvas.drawBitmap(bitmap, null, dest, null)
                                textTop = dest.bottom + TEXT_GAP_PX
                            } finally {
                                bitmap.recycle()
                            }
                        }

                        if (carryingText) {
                            val layout = StaticLayout.Builder
                                .obtain(
                                    screenshot.ocrText,
                                    0,
                                    screenshot.ocrText.length,
                                    textPaint,
                                    PAGE_WIDTH - 2 * MARGIN_PX
                                )
                                .build()
                            canvas.save()
                            canvas.translate(MARGIN_PX.toFloat(), textTop)
                            canvas.clipRect(
                                0f,
                                0f,
                                (PAGE_WIDTH - 2 * MARGIN_PX).toFloat(),
                                (PAGE_HEIGHT - MARGIN_PX - textTop).coerceAtLeast(0f)
                            )
                            layout.draw(canvas)
                            canvas.restore()
                        }
                    } finally {
                        document.finishPage(page)
                    }
                }

                val directory = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
                val file = File(directory, "snapshort-export-${System.currentTimeMillis()}.pdf")
                FileOutputStream(file).use { output -> document.writeTo(output) }
                file
            } finally {
                document.close()
            }
        }

    /** Bounds-first sampled decode, capped at [MAX_IMAGE_DIMENSION] px per side. */
    private fun decodeSampled(contentUri: String): Bitmap? {
        val uri = Uri.parse(contentUri)
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: return null

        return applyExifRotation(uri, bitmap)
    }

    private fun applyExifRotation(uri: Uri, bitmap: Bitmap): Bitmap {
        val degrees = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (
                    exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    /**
     * Prefers an explicit Ethiopic-capable font file when the
     * device ships one; falls back to the platform default,
     * whose per-glyph fallback covers Ethiopic on modern Android.
     */
    private fun resolveTextTypeface(): Typeface {
        for (path in ETHIOPIC_FONT_PATHS) {
            val file = File(path)
            if (file.isFile) {
                val typeface = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (typeface != null) return typeface
            }
        }
        return Typeface.DEFAULT
    }

    companion object {
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842
        private const val MARGIN_PX = 36
        private const val TEXT_AREA_PX = 200
        private const val TEXT_GAP_PX = 12f
        private const val TEXT_SIZE_PX = 12f
        private const val MAX_IMAGE_DIMENSION = 1600
        private const val EXPORTS_DIR = "exports"

        private val ETHIOPIC_FONT_PATHS = listOf(
            "/system/fonts/NotoSansEthiopic-Regular.ttf",
            "/system/fonts/NotoSansEthiopic-Regular.otf",
            "/system/fonts/NotoSansEthiopic.ttf"
        )
    }
}
