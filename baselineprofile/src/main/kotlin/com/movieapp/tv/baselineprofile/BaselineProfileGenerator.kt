package com.movieapp.tv.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the app's Baseline Profile on a connected device:
 * `./gradlew :app:generateBaselineProfile`. The output lands in
 * app/src/release/generated/baselineProfiles and ships inside the release APK.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
  @get:Rule
  val rule = BaselineProfileRule()

  @Test
  fun generate() = rule.collect(packageName = PACKAGE_NAME, includeInStartupProfile = true) {
    pressHome()
    startActivityAndWait()
    waitForHomeContent()
    browseHomeAndOpenDetail()
  }
}
