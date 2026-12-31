package com.snapsort.benchmark

import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold-start timings for SnapSort's MainActivity across the three
 * compilation modes. BaselineProfiles mode is the number that
 * ships, once a profile has been generated and committed.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupColdNoCompilation() = benchmarkRule.measureRepeated(
        packageName = "com.snapsort.app",
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.None,
        startupMode = StartupMode.COLD,
        iterations = 10
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun startupColdPartialCompilation() = benchmarkRule.measureRepeated(
        packageName = "com.snapsort.app",
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.COLD,
        iterations = 10
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun startupColdBaselineProfiles() = benchmarkRule.measureRepeated(
        packageName = "com.snapsort.app",
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.BaselineProfiles(),
        startupMode = StartupMode.COLD,
        iterations = 10
    ) {
        pressHome()
        startActivityAndWait()
    }
}
