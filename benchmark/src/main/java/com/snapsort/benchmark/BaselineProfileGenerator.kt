package com.snapsort.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.StartupMode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the Baseline Profile shipped in the release build.
 * Run on a real device:
 *
 *   ./gradlew :app:generateBaselineProfile
 *
 * The walk is best-effort by design: on a fresh install it rides
 * through onboarding to Home; with screenshots seeded (see
 * scripts/generate_screenshots.py) it also scrolls the library
 * grid so image-loading and paging code lands in the profile.
 * Absent controls are skipped, never asserted.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = "com.snapsort.app",
        startupMode = StartupMode.COLD,
        iterations = 15,
        stableIterations = 3
    ) {
        pressHome()
        startActivityAndWait()
        waitForIdle()

        // Onboarding (fresh installs): Skip → privacy "Not now" →
        // notifications "Don't allow" → Browse lands on Home.
        device.clickTextIfPresent("Skip")
        device.clickTextIfPresent("Not now")
        device.clickTextIfPresent("Don't allow")
        device.clickTextIfPresent("Browse")
        waitForIdle()

        // Visit every tab so all main surfaces compile into the profile.
        listOf("Search tab", "Folders tab", "Settings tab", "Home tab")
            .forEach { description ->
                if (device.wait(Until.hasObject(By.desc(description)), 2_000) == true) {
                    device.findObject(By.desc(description)).click()
                    waitForIdle()
                }
            }

        // Scroll the Home library grid: paging + Coil image paths.
        swipeUpTimes(10)
        swipeDownTimes(10)
    }
}

private fun UiDevice.clickTextIfPresent(text: String) {
    if (wait(Until.hasObject(By.text(text)), 2_000) == true) {
        findObject(By.text(text))?.click()
    }
}
