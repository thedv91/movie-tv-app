package com.movieapp.tv.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start to first Home content, without and with the Baseline Profile. Numbers
 * only mean something on the target TV hardware, not on an emulator.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
  @get:Rule
  val rule = MacrobenchmarkRule()

  @Test
  fun startupWithoutProfile() = startup(CompilationMode.None())

  @Test
  fun startupWithBaselineProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

  private fun startup(mode: CompilationMode) = rule.measureRepeated(
    packageName = PACKAGE_NAME,
    metrics = listOf(StartupTimingMetric()),
    compilationMode = mode,
    startupMode = StartupMode.COLD,
    iterations = 10,
    setupBlock = { pressHome() },
  ) {
    startActivityAndWait()
    waitForHomeContent()
  }
}
