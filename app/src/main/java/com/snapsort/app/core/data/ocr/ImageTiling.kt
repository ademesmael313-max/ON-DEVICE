package com.snapsort.app.core.data.ocr

/** A rectangular tile (x,y = top-left in the source bitmap). */
data class TileRegion(val x: Int, val y: Int, val width: Int, val height: Int)

/**
 * Vertical tiling for very tall screenshots (chat scrolls, long
 * receipts). ML Kit accuracy drops on extreme aspect ratios, so
 * tall images are cut into overlapping horizontal strips and the
 * results merged (see [mergeTileLines]).
 */
object ImageTiling {

    /** Images taller than this (px, after downsampling) get tiled. */
    const val MAX_SINGLE_HEIGHT = 2_400

    /** Tile height before the last partial tile. */
    const val TILE_HEIGHT = 1_200

    /** Overlap between consecutive tiles, px (downsampled space). */
    const val OVERLAP = 200

    /**
     * Computes the tiles covering a [width]×[height] bitmap.
     * Tiles are full-width; consecutive tiles overlap by [OVERLAP]
     * px so no text line is sliced in half at a boundary, and the
     * final tile is clamped to the bottom edge.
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
     * True when this bitmap should be tiled (tall-screenshot case).
     * Width is considered too: a very tall-but-narrow strip tiles,
     * a merely large photo does not.
     */
    fun shouldTile(width: Int, height: Int): Boolean =
        height > MAX_SINGLE_HEIGHT && height > width
}
