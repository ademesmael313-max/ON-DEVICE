package com.snapsort.app.core.data.ocr

import com.snapsort.app.domain.model.BoundingBox
import com.snapsort.app.domain.model.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests: tiling geometry, pause thresholds, backoff, dedupe. */
class OcrLogicTest {

    @Test
    fun `small images are a single tile`() {
        val regions = ImageTiling.tileRegions(width = 1080, height = 2_000)
        assertEquals(1, regions.size)
        assertEquals(2_000, regions[0].height)
        assertFalse(ImageTiling.shouldTile(width = 1080, height = 2_000))
    }

    @Test
    fun `very tall screenshots are tiled with overlap and full coverage`() {
        val height = 5_000
        val regions = ImageTiling.tileRegions(width = 1080, height = height)
        assertTrue(ImageTiling.shouldTile(width = 1080, height = height))
        assertTrue(regions.size > 1)
        // First tile starts at the top; last tile ends at the bottom.
        assertEquals(0, regions.first().y)
        assertEquals(height, regions.last().y + regions.last().height)
        // Consecutive tiles overlap (no sliced text lines lost).
        for (i in 0 until regions.size - 1) {
            val current = regions[i]
            val next = regions[i + 1]
            assertTrue(next.y < current.y + current.height)
            assertEquals(
                ImageTiling.OVERLAP,
                current.y + current.height - next.y
            )
        }
    }

    @Test
    fun `wide short images are not tiled`() {
        assertFalse(ImageTiling.shouldTile(width = 4_000, height = 3_000))
        assertTrue(ImageTiling.shouldTile(width = 900, height = 3_000))
    }

    @Test
    fun `pause thresholds`() {
        val plenty = Long.MAX_VALUE
        // Low battery, not charging -> pause.
        assertEquals(
            PauseReason.LOW_BATTERY,
            ProcessingConstraints.evaluatePauseReason(10, isCharging = false, plenty)
        )
        // Low battery but charging -> keep going.
        assertEquals(
            null,
            ProcessingConstraints.evaluatePauseReason(10, isCharging = true, plenty)
        )
        // Healthy battery -> keep going.
        assertEquals(
            null,
            ProcessingConstraints.evaluatePauseReason(80, isCharging = false, plenty)
        )
        // Low storage wins over battery.
        assertEquals(
            PauseReason.LOW_STORAGE,
            ProcessingConstraints.evaluatePauseReason(
                5,
                isCharging = false,
                ProcessingConstraints.MIN_FREE_STORAGE_BYTES - 1
            )
        )
    }

    @Test
    fun `backoff grows exponentially and caps`() {
        assertEquals(1_000L, OcrQueue.backoffMillis(1))
        assertEquals(2_000L, OcrQueue.backoffMillis(2))
        assertEquals(4_000L, OcrQueue.backoffMillis(3))
        assertEquals(8_000L, OcrQueue.backoffMillis(10))
    }

    @Test
    fun `sample size is limited by width only, never by height`() {
        // The Phase 1 bug: limiting by the long edge shrank a
        // 1080x9000 screenshot to ~135px wide before tiling ran.
        // Width-limited: full width kept, height handled by strips.
        assertEquals(1, BitmapLoader.calculateSampleSize(1080, 9000, 2048))
        assertEquals(1, BitmapLoader.calculateSampleSize(1440, 3200, 2048))
        assertEquals(1, BitmapLoader.calculateSampleSize(1080, 2400, 4096))
        // Wide images still downsample so decoded width <= maxWidth.
        assertEquals(2, BitmapLoader.calculateSampleSize(4000, 9000, 2048))
        assertEquals(4, BitmapLoader.calculateSampleSize(6000, 3000, 2048))
        assertTrue(4000 / BitmapLoader.calculateSampleSize(4000, 9000, 2048) <= 2048)
        assertTrue(6000 / BitmapLoader.calculateSampleSize(6000, 3000, 2048) <= 2048)
    }

    @Test
    fun `very tall image is covered by overlapping strips`() {
        val regions = ImageTiling.tileRegions(width = 1080, height = 9_000)
        assertEquals(6, regions.size)
        assertEquals(0, regions.first().y)
        assertEquals(9_000, regions.last().y + regions.last().height)
        assertTrue(regions.all { it.x == 0 && it.width == 1080 })
        for (i in 0 until regions.size - 1) {
            assertEquals(
                ImageTiling.OVERLAP,
                regions[i].y + regions[i].height - regions[i + 1].y
            )
        }
    }

    @Test
    fun `display size swaps dimensions for quarter turns`() {
        assertEquals(1080 to 9000, ImageTiling.displaySize(1080, 9000, 0))
        assertEquals(1080 to 9000, ImageTiling.displaySize(9000, 1080, 90))
        assertEquals(1080 to 1920, ImageTiling.displaySize(1080, 1920, 180))
        assertEquals(1080 to 9000, ImageTiling.displaySize(9000, 1080, 270))
    }

    @Test
    fun `toStoredRect maps display strips back to stored pixels`() {
        // Upright: identity.
        assertEquals(
            TileRegion(0, 1000, 1080, 1800),
            ImageTiling.toStoredRect(TileRegion(0, 1000, 1080, 1800), 1080, 9000, 0)
        )
        // Stored landscape rotated 90 CW to display: a display strip
        // near the bottom reads from the stored right edge.
        assertEquals(
            TileRegion(8000, 0, 1000, 1080),
            ImageTiling.toStoredRect(TileRegion(0, 8000, 1080, 1000), 9000, 1080, 90)
        )
        // 270 CW: display top strip reads from the stored right edge.
        assertEquals(
            TileRegion(7200, 0, 1800, 1080),
            ImageTiling.toStoredRect(TileRegion(0, 0, 1080, 1800), 9000, 1080, 270)
        )
        // 180: mirrored both axes.
        assertEquals(
            TileRegion(970, 1850, 100, 50),
            ImageTiling.toStoredRect(TileRegion(10, 20, 100, 50), 1080, 1920, 180)
        )
        // Out-of-bounds display rects are clamped to stored bounds.
        assertEquals(
            TileRegion(0, 8950, 1080, 50),
            ImageTiling.toStoredRect(TileRegion(0, 8950, 1080, 100), 1080, 9000, 0)
        )
    }

    @Test
    fun `overlap duplicate lines are removed keeping reading order`() {
        val top = OcrLine(
            text = "Coffee receipt",
            boundingBox = BoundingBox(10, 100, 500, 140)
        )
        val dupInNextTile = OcrLine(
            text = "coffee receipt",
            boundingBox = BoundingBox(12, 110, 498, 138)
        )
        val later = OcrLine(
            text = "Total 42",
            boundingBox = BoundingBox(10, 900, 500, 940)
        )
        val merged = OcrProcessor.dedupeLines(listOf(top, later, dupInNextTile))
        assertEquals(2, merged.size)
        assertEquals("Coffee receipt", merged[0].text)
        assertEquals("Total 42", merged[1].text)
    }
}
