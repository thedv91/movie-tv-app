package com.movieapp.tv.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

const val PACKAGE_NAME = "com.movieapp.tv"

private const val CONTENT_TIMEOUT_MS = 15_000L
private const val SETTLE_MS = 600L

/** Waits for Home to draw live data: the first content row's heading. */
fun MacrobenchmarkScope.waitForHomeContent() {
  device.wait(Until.hasObject(By.text("Phim Mới Cập Nhật")), CONTENT_TIMEOUT_MS)
}

/**
 * The path most viewers take: down through the Home rows, along one row, into a
 * title's detail page and back. It covers the hero, card focus and image loading,
 * row scrolling and the detail screen.
 */
fun MacrobenchmarkScope.browseHomeAndOpenDetail() {
  repeat(6) {
    device.pressDPadDown()
    device.waitForIdle(SETTLE_MS)
  }
  repeat(4) {
    device.pressDPadRight()
    device.waitForIdle(SETTLE_MS)
  }
  device.pressDPadCenter()
  device.wait(Until.hasObject(By.desc("Quay lại")), CONTENT_TIMEOUT_MS)
  device.pressDPadDown()
  device.waitForIdle(SETTLE_MS)
  device.pressBack()
  device.waitForIdle(SETTLE_MS)
  repeat(6) {
    device.pressDPadUp()
    device.waitForIdle(SETTLE_MS)
  }
}
