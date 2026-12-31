package com.snapsort.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope

/** Vertical swipe helpers shared by the profile walk and benchmarks. */
internal fun MacrobenchmarkScope.swipeUpTimes(times: Int) {
    repeat(times) {
        device.swipe(
            device.displayWidth / 2,
            device.displayHeight * 3 / 4,
            device.displayWidth / 2,
            device.displayHeight / 4,
            24
        )
    }
}

internal fun MacrobenchmarkScope.swipeDownTimes(times: Int) {
    repeat(times) {
        device.swipe(
            device.displayWidth / 2,
            device.displayHeight / 4,
            device.displayWidth / 2,
            device.displayHeight * 3 / 4,
            24
        )
    }
}
