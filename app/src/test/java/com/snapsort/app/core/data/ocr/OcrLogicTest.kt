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
    fun `sample size keeps long edge bounded`() {
        // 4000x9000 -> sample 8 -> 500x1125, under the 2048 cap.
        val sample = BitmapLoader.calculateSampleSize(4000, 9000, 2048)
        assertEquals(8, sample)
        assertTrue(maxOf(4000 / sample, 9000 / sample) <= 2048)
        // Already small -> no sampling.
        assertEquals(1, BitmapLoader.calculateSampleSize(1080, 2400, 4096))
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
