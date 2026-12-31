package com.snapsort.app.core.data.ocr

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import kotlin.math.max

/**
 * Loads image pixels for OCR with bounded memory, plus EXIF
 * orientation metadata.
 *
 * Two load shapes:
 * - Strip path (preferred): [probe] bounds, [planStrips] from the
 *   display dimensions, then [withRegionDecoder]/[decodeRegion]
 *   read the image in vertical strips, so a 1080×9000 screenshot
 *   never materializes its full bitmap — peak memory stays at one
 *   strip. Sample size is chosen from the **width** only (see
 *   [calculateSampleSize]): limiting by the long edge would shrink
 *   a 9000px-tall screenshot to a ~250px-wide thumbnail before
 *   striping ever sees it.
 * - [loadDownsampled] (fallback for formats region decoding
 *   cannot read): the legacy whole-image downsample.
 *
 * Callers must recycle every returned bitmap when done.
 */
class BitmapLoader(
    private val contentResolver: android.content.ContentResolver
) {

    /**
     * Bounds and orientation of an image without decoding pixels.
     * Reading bounds never yields a bitmap — a decode with
     * `inJustDecodeBounds=true` returns null by design — so
     * validity is checked via `outWidth/outHeight` instead of
     * the decode result.
     */
    internal data class ImageInfo(
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val mimeType: String?
    )

    private fun openStream(uri: Uri): InputStream =
        contentResolver.openInputStream(uri)
            ?: throw FileNotFoundException("Cannot open $uri")

    /** Probes bounds + EXIF rotation. Returns null if not a decodable image. */
    fun probe(uri: Uri): ImageInfo? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        return ImageInfo(
            width = bounds.outWidth,
            height = bounds.outHeight,
            rotationDegrees = readExifRotation(uri),
            mimeType = bounds.outMimeType
        )
    }

    /**
     * The strips to decode for OCR: the number of strips, each
     * strip's region in **stored** (file) coordinates at 1-sample,
     * and the sample size to decode with. Display-space strip
     * [ImageTiling.tileRegions] come first; each is mapped back
     * to stored space via [ImageTiling.toStoredRect] so rotated
     * photos decode the right pixels into each strip.
     */
    internal data class StripPlan(
        val displayWidth: Int,
        val displayHeight: Int,
        val sampleSize: Int,
        /** Clockwise degrees from stored pixels to display pixels. */
        val rotationDegrees: Int,
        /** Stored-space rects (at 1-sample / original resolution). */
        val storedRects: List<TileRegion>,
        /** Display-space rects (original resolution); y is the strip's vertical offset for box remapping. */
        val displayRects: List<TileRegion>
    )

    internal fun planStrips(info: ImageInfo): StripPlan {
        val (displayWidth, displayHeight) =
            ImageTiling.displaySize(info.width, info.height, info.rotationDegrees)
        val sampleSize = calculateSampleSize(
            width = displayWidth,
            height = displayHeight,
            maxWidth = MAX_STRIP_WIDTH
        )
        val sampledWidth = max(1, displayWidth / sampleSize)
        val sampledHeight = max(1, displayHeight / sampleSize)
        val displayStrips = ImageTiling.tileRegions(sampledWidth, sampledHeight)
        // Display strips are at 1/sampleSize scale: convert to
        // original display pixels, then to stored coordinates.
        // Clamp to the remaining display extent so odd dimensions
        // (e.g. height 9001 at sample 2) still cover every pixel.
        val displayRects = displayStrips.map { strip ->
            val x = strip.x * sampleSize
            val y = strip.y * sampleSize
            TileRegion(
                x = x,
                y = y,
                width = minOf(strip.width * sampleSize, displayWidth - x),
                height = minOf(strip.height * sampleSize, displayHeight - y)
            )
        }
        val storedRects = displayRects.map { originalRect ->
            ImageTiling.toStoredRect(
                displayRect = originalRect,
                storedWidth = info.width,
                storedHeight = info.height,
                rotationDegrees = info.rotationDegrees
            )
        }
        return StripPlan(
            displayWidth = displayWidth,
            displayHeight = displayHeight,
            sampleSize = sampleSize,
            rotationDegrees = info.rotationDegrees,
            storedRects = storedRects,
            displayRects = displayRects
        )
    }

    /**
     * Runs [block] with a region decoder for [uri] open, recycling
     * the decoder and closing the descriptor afterwards. Returns
     * null when the format cannot be region-decoded (rare) so the
     * caller can fall back to a whole-image decode. The descriptor
     * must stay open for the decoder's whole lifetime, so the
     * decoder is never handed out beyond this call.
     */
    suspend fun <T> withRegionDecoder(
        uri: Uri,
        block: suspend (BitmapRegionDecoder) -> T
    ): T? {
        val pfd = contentResolver.openFileDescriptor(uri, "r")
            ?: throw FileNotFoundException("Cannot open $uri")
        try {
            val decoder = BitmapRegionDecoder.newInstance(pfd.fileDescriptor, false)
                ?: return null
            try {
                return block(decoder)
            } finally {
                decoder.recycle()
            }
        } finally {
            pfd.close()
        }
    }

    /**
     * Decodes one stored-space [rect] from [decoder] at the plan's
     * sample size and rotates it to display orientation. The
     * returned bitmap is upright, so the engine is fed with
     * rotation 0 and line boxes come back already in display
     * coordinates. Caller recycles the returned bitmap.
     */
    fun decodeRegion(
        decoder: BitmapRegionDecoder,
        rect: TileRegion,
        plan: StripPlan
    ): Bitmap {
        val options = BitmapFactory.Options().apply {
            inSampleSize = plan.sampleSize
            // ARGB_8888 is the only config ML Kit accepts reliably;
            // inPreferredConfig is a hint, decode may still vary.
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val region = Rect(rect.x, rect.y, rect.x + rect.width, rect.y + rect.height)
        val raw = decoder.decodeRegion(region, options)
            ?: throw IOException("Region decode failed at $rect")
        return rotate(raw, plan.rotationDegrees)
    }

    /** Rotates [bitmap] CW by [rotationDegrees]; recycles the source if a new bitmap is produced. */
    private fun rotate(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    /**
     * Legacy whole-image load (fallback when region decoding is
     * unsupported, e.g. some formats): bounds-checked probe,
     * then a width-limited downsample of the full image. Not used
     * for very tall images — the whole decoded bitmap would be
     * huge; callers check height before falling back.
     */
    fun loadDownsampled(uri: Uri, info: ImageInfo): LoadedImage {
        // The decoded bitmap is in stored orientation; the engine
        // rotates it, so its boxes live in display space. Sampling
        // and scale must therefore be based on display dimensions:
        // a 90°/270° image's display width is the stored height.
        val quarterTurn = info.rotationDegrees == 90 || info.rotationDegrees == 270
        val displayWidth = if (quarterTurn) info.height else info.width
        val displayHeight = if (quarterTurn) info.width else info.height
        val sampleSize = calculateSampleSize(displayWidth, displayHeight, MAX_DIMENSION)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = openStream(uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: throw IOException("Decode failed for $uri")
        val rotatedWidth = if (quarterTurn) bitmap.height else bitmap.width
        return LoadedImage(
            bitmap = bitmap,
            rotationDegrees = info.rotationDegrees,
            scaleToOriginal = displayWidth.toFloat() / rotatedWidth,
            originalWidth = info.width,
            originalHeight = info.height
        )
    }

    /** Everything the OCR pipeline needs: bitmap (recycle when done), rotation, and original-space mapping. */
    data class LoadedImage(
        val bitmap: Bitmap,
        val rotationDegrees: Int,
        val scaleToOriginal: Float,
        val originalWidth: Int,
        val originalHeight: Int
    )

    private fun readExifRotation(uri: Uri): Int {
        // MediaStore screenshots live on file paths; SAF/content
        // URIs usually still expose a path suffix. Best effort:
        // a miss just means "assume upright", which is correct
        // for nearly all screenshots.
        val stream: InputStream = try {
            contentResolver.openInputStream(uri)
        } catch (_: SecurityException) {
            null
        } ?: return 0
        return stream.use {
            try {
                val exif = ExifInterface(it)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } catch (_: IOException) {
                0
            }
        }
    }

    companion object {
        /**
         * Max dimension of the legacy whole-image fallback, and of
         * any single strip's width in the strip path. Width-only
         * on purpose: tall screenshots keep their full width so
         * text stays legible, with height handled by striping.
         */
        const val MAX_DIMENSION = 2_048
        const val MAX_STRIP_WIDTH = 2_048

        /**
         * Largest power-of-two sample size that keeps the decoded
         * **width** ≤ [maxWidth]. Height is deliberately not
         * considered: a 1080×9000 screenshot samples at 1 (full
         * width) and the caller strips it, instead of shrinking
         * its width to ~250px. A 1440-wide phone screenshot also
         * samples at 1; a 6000px-wide photo samples by 4 to 1500px.
         */
        fun calculateSampleSize(width: Int, height: Int, maxWidth: Int): Int {
            var sampleSize = 1
            var currentWidth = width
            while (currentWidth / 2 >= maxWidth / 2 && currentWidth > maxWidth) {
                currentWidth /= 2
                sampleSize *= 2
            }
            return sampleSize
        }

        /** Convenience overload matching the original signature. */
        fun calculateSampleSize(width: Int, height: Int): Int =
            calculateSampleSize(width, height, MAX_DIMENSION)
    }
}
