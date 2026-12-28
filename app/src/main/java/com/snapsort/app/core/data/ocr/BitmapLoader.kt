package com.snapsort.app.core.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import com.snapsort.app.core.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import javax.inject.Inject

/** A downsampled bitmap plus the mapping back to original pixels. */
data class LoadedImage(
    val bitmap: Bitmap,
    val rotationDegrees: Int,
    /** originalWidth / bitmapWidth (same for height, aspect kept). */
    val scaleToOriginal: Float,
    val originalWidth: Int,
    val originalHeight: Int
)

/**
 * Safe image loading for OCR: two-pass decode (bounds, then a
 * power-of-two sampled decode) capped at [MAX_DIMENSION] px on the
 * long edge. A 4,000×9,000 screenshot decodes to ~900×2,048
 * (~7 MB ARGB) instead of ~144 MB — this is what keeps a
 * 500-image backlog out of OOM territory. Callers own [LoadedImage]
 * and must recycle the bitmap.
 */
class BitmapLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun loadDownsampled(uri: Uri, maxDimension: Int = MAX_DIMENSION): LoadedImage =
        withContext(ioDispatcher) {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
                    ?: throw FileNotFoundException("Cannot decode bounds: $uri")
            } ?: throw FileNotFoundException("Cannot open: $uri")

            val rotation = readExifRotation(uri)
            val sampleSize = calculateSampleSize(
                width = bounds.outWidth,
                height = bounds.outHeight,
                maxDimension = maxDimension
            )
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: throw FileNotFoundException("Cannot decode image: $uri")

            LoadedImage(
                bitmap = bitmap,
                rotationDegrees = rotation,
                scaleToOriginal = if (bitmap.width > 0) {
                    bounds.outWidth.toFloat() / bitmap.width.toFloat()
                } else {
                    1f
                },
                originalWidth = bounds.outWidth,
                originalHeight = bounds.outHeight
            )
        }

    private fun readExifRotation(uri: Uri): Int {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        return when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }

    companion object {
        const val MAX_DIMENSION = 2048

        /** Largest power-of-two sample keeping the long edge <= [maxDimension]. */
        fun calculateSampleSize(width: Int, height: Int, maxDimension: Int): Int {
            var sample = 1
            var w = width
            var h = height
            while (maxOf(w, h) > maxDimension && sample < 64) {
                w /= 2
                h /= 2
                sample *= 2
            }
            return sample
        }
    }
}
