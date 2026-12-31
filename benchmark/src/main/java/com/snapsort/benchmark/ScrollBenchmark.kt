package com.snapsort.benchmark

import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame-timing benchmarks over the two main scrolling surfaces.
 *
 * Preconditions (see scripts/generate_screenshots.py): onboarding
 * completed and 5,000 screenshots indexed. Without data these
 * still run, but they measure an empty list — seed first for
 * representative numbers.
 */
@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun scrollHomeGrid() = benchmarkRule.measureRepeated(
        packageName = "com.snapsort.app",
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.BaselineProfiles(),
        iterations = 5
    ) {
        pressHome()
        startActivityAndWait()
        waitForIdle()
        swipeUpTimes(12)
    }

    @Test
    fun scrollFoldersList() = benchmarkRule.measureRepeated(
        packageName = "com.snapsort.app",
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.BaselineProfiles(),
        iterations = 5
    ) {
        pressHome()
        startActivityAndWait()
        waitForIdle()
        device.wait(Until.hasObject(By.desc("Folders tab")), 3_000)?.let {
            device.findObject(By.desc("Folders tab")).click()
        }
        waitForIdle()
        swipeUpTimes(8)
        // Back to the first folder row for the next iteration.
        repeat(8) {
            device.swipe(
                device.displayWidth / 2,
                device.displayHeight / 4,
                device.displayWidth / 2,
                device.displayHeight * 3 / 4,
                24
            )
        }
        waitForIdle()
    }
}
