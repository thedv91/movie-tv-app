package com.movieapp.tv.ui.components

import com.movieapp.tv.ui.common.formatRating
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.data.image.CARD_IMAGE_WIDTH
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.restorableFocus
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Muted
import com.movieapp.tv.ui.theme.Rating
import com.movieapp.tv.ui.theme.Surface as SurfaceColor
import com.movieapp.tv.ui.theme.Warning
import kotlinx.coroutines.delay

/** A card must hold focus this long before its detail page is prefetched, so a fast scroll does not fire a request per card. */
private const val PREFETCH_DWELL_MS = 350L

// The card losing focus clears first, so the eye follows the one gaining it.
private const val INFO_FADE_IN_MS = 180
private const val INFO_FADE_OUT_MS = 120

private val CardShape = RoundedCornerShape(8.dp)

/** Near-opaque behind the text, because many posters print their own title there. */
private val CaptionScrim = Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color.Black.copy(alpha = 0.85f), 1f to Color.Black.copy(alpha = 0.96f))

// Passed as whole styles: tv-material's default line height and letter spacing are sized for 16 sp body text.
// The heading line break evens out a two-line title, so its last word does not sit alone.
private val CaptionTitleStyle = TextStyle(color = Color.White, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading)
private val CaptionFactStyle = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)

/** The year and score chips; sized so "2026" and "10.0" fit side by side on the narrowest cards, those of the Top 10 page. */
private val CornerChip = Modifier.background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 2.dp)
private val CornerChipStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold)

/**
 * Portrait card. At rest it draws only the artwork, the viewer's progress and, for a title in
 * the weekly chart, its [chartRank]; the year, score, title and facts are composed only
 * while the card holds focus or fades them out after losing it, because laying out that text
 * dominates a card's cost on TV hardware. The rank stays at rest because the chart holds
 * twenty titles, so few cards on a screen carry one. The detail prefetch has its own gate, [PREFETCH_DWELL_MS].
 */
@Composable
fun MovieCard(
  movie: Movie,
  progress: Float?,
  onClick: () -> Unit,
  onDwell: () -> Unit,
  focusMemory: FocusMemory,
  focusKey: String,
  modifier: Modifier = Modifier,
  width: Dp = 160.dp,
  imageHeight: Dp = 240.dp,
  chartRank: Int? = null,
) {
  var focused by remember { mutableStateOf(false) }
  val currentOnDwell by rememberUpdatedState(onDwell)
  LaunchedEffect(focused) {
    if (focused) {
      delay(PREFETCH_DWELL_MS)
      currentOnDwell()
    }
  }
  val infoAlpha = animateFloatAsState(if (focused) 1f else 0f, tween(if (focused) INFO_FADE_IN_MS else INFO_FADE_OUT_MS), label = "card-info")
  // Derived, so the card recomposes when the fade starts and ends rather than on each of its frames.
  val isInfoVisible by remember { derivedStateOf { infoAlpha.value > 0f } }
  Surface(
    onClick = onClick,
    modifier = modifier
      .restorableFocus(focusMemory, focusKey)
      .onFocusChanged { focused = it.isFocused }
      .size(width = width, height = imageHeight + if (progress != null) 3.dp else 0.dp),
    shape = ClickableSurfaceDefaults.shape(CardShape),
    colors = ClickableSurfaceDefaults.colors(containerColor = SurfaceColor, focusedContainerColor = SurfaceColor),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = CardShape)),
  ) {
    Column {
      Box(Modifier.fillMaxWidth().weight(1f)) {
        AsyncImage(
          model = sizedImageUrl(movie.thumbUrl, CARD_IMAGE_WIDTH),
          contentDescription = movie.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        if (focused || isInfoVisible) {
          val infoFade = Modifier.graphicsLayer { alpha = infoAlpha.value }
          CardBadges(movie, chartRank, infoFade, Modifier.align(Alignment.TopStart).fillMaxWidth().padding(6.dp))
          CardCaption(movie, Modifier.align(Alignment.BottomStart).fillMaxWidth().then(infoFade))
        } else if (chartRank != null) {
          RankBadge(chartRank, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
      }
      if (progress != null) ProgressLine(progress, 3.dp, Modifier.fillMaxWidth())
    }
  }
}

/**
 * The release year on the left and the score on the right. A charted card keeps its rank where
 * it sits at rest and puts the year under it, because narrow cards cannot fit all three abreast.
 * [infoFade] applies to the year and score only: the rank is on the card at rest too, so fading it would blink.
 */
@Composable
private fun CardBadges(movie: Movie, chartRank: Int?, infoFade: Modifier, modifier: Modifier) {
  val rating = movie.tmdbRating
  Row(modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      if (chartRank != null) RankBadge(chartRank)
      if (movie.releaseYear > 0) Text(movie.releaseYear.toString(), style = CornerChipStyle, color = Color.White, maxLines = 1, softWrap = false, modifier = infoFade.then(CornerChip))
    }
    Spacer(Modifier.weight(1f))
    if (rating != null && rating > 0) {
      Row(infoFade.then(CornerChip), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Rating, modifier = Modifier.size(8.dp))
        Text(formatRating(rating), style = CornerChipStyle, color = Rating, maxLines = 1, softWrap = false)
      }
    }
  }
}

@Composable
private fun CardCaption(movie: Movie, modifier: Modifier) {
  val isTrailer = movie.status == MovieStatus.TRAILER
  val label = when {
    isTrailer -> "Trailer"
    movie.episodeCurrent.isNotEmpty() -> movie.episodeCurrent
    movie.type == MovieType.SINGLE -> "Phim lẻ"
    else -> "Phim bộ"
  }
  val release = listOf(movie.quality.uppercase(), movie.language).filter { it.isNotEmpty() }.joinToString(" · ")
  Column(
    modifier.background(CaptionScrim).padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(movie.title, style = CaptionTitleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(label, style = CaptionFactStyle, color = if (isTrailer) Warning else Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (release.isNotEmpty()) Text(release, style = CaptionFactStyle, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
  Text(
    "#$rank",
    modifier = modifier.background(Accent, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    color = AccentForeground,
    fontSize = 11.sp,
    fontWeight = FontWeight.ExtraBold,
  )
}
