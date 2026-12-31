package com.snapsort.app.core.data.ocr

/** A rectangular region (x,y = top-left). Used for display-space strips and stored-space decode rects. */
data class TileRegion(val x: Int, val y: Int, val width: Int, val height: Int)

/**
 * Vertical strip planning for tall screenshots (chat scrolls, long
 * receipts) plus the coordinate transforms between *display* space
 * (the upright image the user sees; ML Kit boxes and persisted
 * highlight boxes live here) and *stored* space (raw pixel order
 * in the file, before EXIF rotation).
 *
 * ML Kit accuracy drops on extreme aspect ratios, so tall images
 * are read in overlapping horizontal strips (see [tileRegions])
 * decoded directly from the source with `BitmapRegionDecoder` —
 * the full image is never materialized, keeping peak memory at
 * one strip.
 *
 * All coordinates are exclusive-bounds rectangles: a rect covers
 * [x, x+width) × [y, y+height). Rotation angles are clockwise
 * degrees needed to turn stored pixels into display pixels
 * (EXIF orientation): 0, 90, 180, or 270.
 */
object ImageTiling {

    /** Sampled images taller than this (px) are read in strips. */
    const val MAX_SINGLE_HEIGHT = 2_400

    /** Strip height in sampled px before the last partial strip. */
    const val TILE_HEIGHT = 1_800

    /** Overlap between consecutive strips, sampled px. */
    const val OVERLAP = 240

    /**
     * Computes the strips covering a [width]×[height] sampled
     * display bitmap. Strips are full-width; consecutive strips
     * overlap by [OVERLAP] px so no text line is sliced in half at
     * a boundary, and the final strip is clamped to the bottom edge.
     */
    fun tileRegions(width: Int, height: Int): List<TileRegion> {
        require(width > 0 && height > 0) { "Invalid bitmap size ${width}x$height" }
        if (height <= MAX_SINGLE_HEIGHT) {
            return listOf(TileRegion(0, 0, width, height))
        }
        val step = TILE_HEIGHT - OVERLAP
        val regions = mutableListOf<TileRegion>()
        var y = 0
        while (y < height) {
            val tileHeight = minOf(TILE_HEIGHT, height - y)
            regions += TileRegion(x = 0, y = y, width = width, height = tileHeight)
            if (y + tileHeight >= height) break
            y += step
        }
        return regions
    }

    /**
     * True when this sampled display bitmap should be read in
     * strips (tall-screenshot case). Width is considered too: a
     * very tall-but-narrow strip tiles, a merely large photo does not.
     */
    fun shouldTile(width: Int, height: Int): Boolean =
        height > MAX_SINGLE_HEIGHT && height > width

    /** Display dimensions for a stored image rotated [rotationDegrees] CW to display. */
    fun displaySize(storedWidth: Int, storedHeight: Int, rotationDegrees: Int): Pair<Int, Int> =
        when (normalizedRotation(rotationDegrees)) {
            90, 270 -> storedHeight to storedWidth
            else -> storedWidth to storedHeight
        }

    /**
     * Converts a display-space rect (original, un-sampled pixels)
     * into the stored-space rect covering the same pixels, clamped
     * to the stored bounds. Inverse of rotating the stored image
     * [rotationDegrees] clockwise:
     *
     * - 0°:   stored = display.
     * - 90°:  display(x, y) ← stored(storedH−1−y, x), so the stored
     *         rect starts at (y, storedH−(x+w)) with w/h swapped.
     * - 180°: stored rect is the display rect mirrored both axes.
     * - 270°: display(x, y) ← stored(y, storedW−1−x), so the stored
     *         rect starts at (storedW−(y+h), x) with w/h swapped.
     */
    fun toStoredRect(
        displayRect: TileRegion,
        storedWidth: Int,
        storedHeight: Int,
        rotationDegrees: Int
    ): TileRegion {
        val rect = when (normalizedRotation(rotationDegrees)) {
            90 -> TileRegion(
                x = displayRect.y,
                y = storedHeight - (displayRect.x + displayRect.width),
                width = displayRect.height,
                height = displayRect.width
            )
            180 -> TileRegion(
                x = storedWidth - (displayRect.x + displayRect.width),
                y = storedHeight - (displayRect.y + displayRect.height),
                width = displayRect.width,
                height = displayRect.height
            )
            270 -> TileRegion(
                x = storedWidth - (displayRect.y + displayRect.height),
                y = displayRect.x,
                width = displayRect.height,
                height = displayRect.width
            )
            else -> displayRect
        }
        val x = rect.x.coerceIn(0, storedWidth)
        val y = rect.y.coerceIn(0, storedHeight)
        return TileRegion(
            x = x,
            y = y,
            width = (rect.width).coerceIn(0, storedWidth - x),
            height = (rect.height).coerceIn(0, storedHeight - y)
        )
    }

    private fun normalizedRotation(rotationDegrees: Int): Int =
        ((rotationDegrees % 360) + 360) % 360
}
