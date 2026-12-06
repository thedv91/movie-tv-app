package com.movieapp.tv.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.movieapp.tv.R
import com.movieapp.tv.data.store.SubtitleStyleIds

/**
 * Viewer-selectable subtitle styles. Storage keeps option ids, not values, so an option
 * can be retuned or removed here without migrating saved settings: an unknown id falls
 * back to the default. Ids must match what the React Native build stored.
 */
data class SubtitleOption<T>(val id: String, val label: String, val value: T)

/** Faces with full Vietnamese coverage; only weight 600 is bundled because that is the weight subtitles render in. */
val SUBTITLE_FONTS = listOf<SubtitleOption<FontFamily>>(
  SubtitleOption("default", "Roboto", FontFamily.Default),
  SubtitleOption("be-vietnam-pro", "Be Vietnam Pro", FontFamily(Font(R.font.be_vietnam_pro_600semi_bold, FontWeight.SemiBold))),
  SubtitleOption("inter", "Inter", FontFamily(Font(R.font.inter_600semi_bold, FontWeight.SemiBold))),
  SubtitleOption("lexend", "Lexend", FontFamily(Font(R.font.lexend_600semi_bold, FontWeight.SemiBold))),
  SubtitleOption("noto-sans", "Noto Sans", FontFamily(Font(R.font.noto_sans_600semi_bold, FontWeight.SemiBold))),
  SubtitleOption("open-sans", "Open Sans", FontFamily(Font(R.font.open_sans_600semi_bold, FontWeight.SemiBold))),
  SubtitleOption("condensed", "Roboto Condensed", FontFamily(Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.SemiBold))),
)

val SUBTITLE_COLORS = listOf(
  SubtitleOption("white", "Trắng", Color(0xFFFFFFFF)),
  SubtitleOption("yellow", "Vàng", Color(0xFFFFE14D)),
  SubtitleOption("cyan", "Xanh ngọc", Color(0xFF5CE1E6)),
  SubtitleOption("green", "Xanh lá", Color(0xFF7CEB7C)),
)

/** In dp; the TV lays out at 960x540. */
val SUBTITLE_SIZES = listOf(
  SubtitleOption("small", "Nhỏ", 24),
  SubtitleOption("medium", "Vừa", 30),
  SubtitleOption("large", "Lớn", 36),
  SubtitleOption("xlarge", "Rất lớn", 44),
)

/** Distance from the bottom edge, in dp. */
val SUBTITLE_POSITIONS = listOf(
  SubtitleOption("low", "Thấp", 24),
  SubtitleOption("medium", "Vừa", 48),
  SubtitleOption("high", "Cao", 96),
  SubtitleOption("higher", "Rất cao", 144),
)

/** Clears the seek bar and buttons while they show; a viewer position above this wins. */
const val SUBTITLE_BOTTOM_WITH_CONTROLS = 180

private val DEFAULTS = SubtitleStyleIds()

data class SubtitleStyle(
  val font: SubtitleOption<FontFamily>,
  val color: SubtitleOption<Color>,
  val size: SubtitleOption<Int>,
  val position: SubtitleOption<Int>,
)

private fun <T> List<SubtitleOption<T>>.find(id: String, fallback: String) = firstOrNull { it.id == id } ?: first { it.id == fallback }

fun SubtitleStyleIds.resolve() = SubtitleStyle(
  font = SUBTITLE_FONTS.find(fontId, DEFAULTS.fontId),
  color = SUBTITLE_COLORS.find(colorId, DEFAULTS.colorId),
  size = SUBTITLE_SIZES.find(sizeId, DEFAULTS.sizeId),
  position = SUBTITLE_POSITIONS.find(positionId, DEFAULTS.positionId),
)

/** OK on a style row steps to the next choice in place, so the viewer sees the overlay change without leaving the panel. */
fun <T> List<SubtitleOption<T>>.nextId(current: SubtitleOption<T>): String = this[(indexOf(current) + 1) % size].id
