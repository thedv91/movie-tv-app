package com.movieapp.tv.ui.components

import com.movieapp.tv.ui.common.formatRating
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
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
import com.movieapp.tv.ui.theme.Rating
import com.movieapp.tv.ui.theme.Surface as SurfaceColor
import kotlinx.coroutines.delay

/** A card must hold focus this long before its detail page is prefetched, so a fast scroll does not fire a request per card. */
private const val PREFETCH_DWELL_MS = 350L

private val CardShape = RoundedCornerShape(8.dp)
private val TrailerColor = Color(0xFFD97706)
private val SingleColor = Color(0xD9E11D48)
private val SeriesColor = Color(0xD90284C7)

/**
 * Portrait card. At rest it draws only the artwork, the viewer's progress and, for a title in
 * the weekly chart, its [chartRank]; the other badges, episode label and title are composed
 * only while the card holds focus, because laying out that text dominates a card's cost on TV
 * hardware. The rank stays at rest because the chart holds twenty titles, so few cards on a
 * screen carry one. The detail prefetch has its own gate, [PREFETCH_DWELL_MS].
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
        if (focused) {
          CardBadges(movie, chartRank, Modifier.align(Alignment.TopStart).fillMaxWidth().padding(6.dp))
          CardCaption(movie, hasProgress = progress != null, modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().fillMaxHeight(0.55f))
        } else if (chartRank != null) {
          RankBadge(chartRank, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
      }
      if (progress != null) ProgressLine(progress, 3.dp, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun CardBadges(movie: Movie, chartRank: Int?, modifier: Modifier) {
  val rating = movie.tmdbRating
  Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
    if (chartRank != null) RankBadge(chartRank)
    if (movie.quality.isNotEmpty()) Badge(movie.quality.uppercase(), Accent, AccentForeground)
    if (movie.language.isNotEmpty()) Badge(movie.language, Color.Black.copy(alpha = 0.7f), Color.White, Modifier.widthIn(max = 64.dp))
    if (rating != null && rating > 0) {
      Spacer(Modifier.weight(1f))
      Row(
        Modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Rating, modifier = Modifier.size(8.dp))
        Text(formatRating(rating), color = Rating, fontSize = 10.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun CardCaption(movie: Movie, hasProgress: Boolean, modifier: Modifier) {
  val isTrailer = movie.status == MovieStatus.TRAILER
  val label = when {
    isTrailer -> "Trailer"
    movie.episodeCurrent.isNotEmpty() -> movie.episodeCurrent
    movie.type == MovieType.SINGLE -> "Phim lẻ"
    else -> "Phim bộ"
  }
  val labelColor = when {
    isTrailer -> TrailerColor
    movie.type == MovieType.SINGLE -> SingleColor
    else -> SeriesColor
  }
  Column(
    modifier
      .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
      .padding(start = 6.dp, end = 6.dp, bottom = if (hasProgress) 6.dp else 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
  ) {
    Badge(label, labelColor, Color.White)
    Text(movie.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun Badge(text: String, background: Color, content: Color, modifier: Modifier = Modifier) {
  Text(
    text,
    modifier = modifier.background(background, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    color = content,
    fontSize = 10.sp,
    fontWeight = FontWeight.Bold,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}
