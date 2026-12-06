package com.movieapp.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.tv.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/** The brand yellow; must match `splashscreen_background` in res/values/colors.xml. */
val Accent = Color(0xFFFCC01B)

/** Text on the brand yellow; white on it is unreadable. */
val AccentForeground = Color(0xFF141414)

/** Accent-tinted text on a translucent accent fill (chart badges, active filter chips). */
val AccentText = Color(0xFFFCD34D)

val Background = Color(0xFF08080A)
val Surface = Color(0xFF18181B)
val SurfaceSecondary = Color(0xFF232327)
val Field = Color(0xFF18181B)
val DefaultFill = Color(0xFF27272A)
val Foreground = Color(0xFFFAFAFA)
val Muted = Color(0xFFA1A1AA)
val Warning = Color(0xFFF7B750)
val Rating = Color(0xFFFFD166)

/** The gradients fade into this dark grey rather than into [Background]. */
val ShadeGrey = Color(0xFF141414)

@Composable
fun MovieAppTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = darkColorScheme(
      primary = Accent,
      onPrimary = AccentForeground,
      background = Background,
      onBackground = Foreground,
      surface = Surface,
      onSurface = Foreground,
      surfaceVariant = SurfaceSecondary,
      onSurfaceVariant = Muted,
    ),
  ) {
    // tv-material only sets a content colour inside a Surface; bare text would otherwise draw black.
    CompositionLocalProvider(LocalContentColor provides Foreground, content = content)
  }
}
