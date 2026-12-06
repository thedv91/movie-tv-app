package com.movieapp.tv.ui.common

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class FormatTest {
  private val original = Locale.getDefault()

  @Before
  fun useVietnameseLocale() {
    Locale.setDefault(Locale.forLanguageTag("vi-VN"))
  }

  @After
  fun restoreLocale() {
    Locale.setDefault(original)
  }

  @Test
  fun ratingUsesADotOnAVietnameseDevice() {
    assertEquals("8.4", formatRating(8.4))
  }

  @Test
  fun ratingAlwaysShowsOneDecimal() {
    assertEquals("7.0", formatRating(7.0))
    assertEquals("0.0", formatRating(0.0))
    assertEquals("10.0", formatRating(10.0))
  }
}
