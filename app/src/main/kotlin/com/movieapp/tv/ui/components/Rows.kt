package com.movieapp.tv.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.movieapp.tv.data.image.CARD_IMAGE_WIDTH
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.trapHorizontalFocus
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.Muted
import com.movieapp.tv.ui.theme.Surface

/** Cards whose artwork is requested as soon as a row has data: the visible ones plus the next screenful. */
private const val PRELOADED_CARD_IMAGES = 12

/**
 * Cards a row composes ahead of time while the column above it prefetches the row. It must
 * cover the cards visible at MovieCard's default width (160 dp cards, 12 dp gaps on a 960 dp
 * wide screen); Compose's default of two leaves the rest to the frame the row scrolls in.
 */
private const val PREFETCHED_CARDS_PER_ROW = 6

@Composable
fun RowHeading(text: String, modifier: Modifier = Modifier) {
  Row(modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(width = 4.dp, height = 20.dp).background(Accent, RoundedCornerShape(50)))
    Spacer(Modifier.width(10.dp))
    Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
  }
}

/**
 * A titled horizontal row of cards. Loading shows a skeleton, an error shows a retry
 * button, and an empty row renders nothing.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContentRow(
  title: String,
  items: List<Movie>,
  isLoading: Boolean,
  actions: CardActions,
  focusMemory: FocusMemory,
  rowKey: String,
  modifier: Modifier = Modifier,
  isError: Boolean = false,
  onRetry: (() -> Unit)? = null,
  cardWidth: Dp = 160.dp,
  cardHeight: Dp = 240.dp,
  leftExits: Boolean = false,
) {
  if (isLoading) {
    SkeletonRow(modifier, cardWidth, cardHeight)
    return
  }
  if (isError) {
    Column(modifier.padding(bottom = 32.dp)) {
      RowHeading(title)
      Row(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Không thể tải nội dung", color = Muted, fontSize = 14.sp)
        if (onRetry != null) TvButton(onClick = onRetry, label = "Thử lại", variant = ButtonVariant.SECONDARY)
      }
    }
    return
  }
  if (items.isEmpty()) return

  PreloadCardImages(items)
  Column(modifier.padding(bottom = 32.dp)) {
    RowHeading(title)
    LazyRow(
      state = rememberCardRowState(),
      modifier = Modifier.trapHorizontalFocus(leftExits).focusRestorer(),
      contentPadding = PaddingValues(16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      itemsIndexed(items, key = { index, movie -> "${movie.id}:$index" }, contentType = { _, _ -> "card" }) { _, movie ->
        MovieCard(
          movie = movie,
          progress = actions.progress(movie),
          onClick = { actions.select(movie) },
          onDwell = { actions.dwell(movie) },
          focusMemory = focusMemory,
          focusKey = "$rowKey:${movie.id}",
          width = cardWidth,
          imageHeight = cardHeight,
          chartRank = actions.chartPosition(movie)?.rank,
        )
      }
    }
  }
}

/** A card row's scroll state, composing enough cards ahead while the column above it prefetches the row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberCardRowState() =
  rememberLazyListState(prefetchStrategy = LazyListPrefetchStrategy(nestedPrefetchItemCount = PREFETCHED_CARDS_PER_ROW))

@Composable
internal fun PreloadCardImages(items: List<Movie>) {
  val context = LocalContext.current
  LaunchedEffect(items) { preloadCardImages(context, items, PRELOADED_CARD_IMAGES) }
}

/** Starts fetching the first [count] cards' artwork so the row draws without blank cards. */
fun preloadCardImages(context: Context, movies: List<Movie>, count: Int) {
  val loader = SingletonImageLoader.get(context)
  movies.take(count).forEach { movie ->
    val url = sizedImageUrl(movie.thumbUrl, CARD_IMAGE_WIDTH)
    if (url.isNotEmpty()) loader.enqueue(ImageRequest.Builder(context).data(url).build())
  }
}

@Composable
fun SkeletonCard(modifier: Modifier = Modifier, width: Dp = 180.dp, height: Dp = 270.dp) {
  Box(modifier.size(width = width, height = height).background(Surface, RoundedCornerShape(8.dp)))
}

/** Sized like the row it stands in for, so the column below does not move when the cards arrive. */
@Composable
fun SkeletonRow(modifier: Modifier = Modifier, cardWidth: Dp = 180.dp, cardHeight: Dp = 270.dp) {
  Column(modifier.padding(bottom = 32.dp)) {
    Box(Modifier.padding(start = 16.dp, bottom = 16.dp).size(width = 192.dp, height = 20.dp).background(Surface, RoundedCornerShape(4.dp)))
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      repeat(5) { SkeletonCard(width = cardWidth, height = cardHeight) }
    }
  }
}

@Composable
fun ErrorState(
  modifier: Modifier = Modifier,
  message: String = "Đã xảy ra lỗi. Vui lòng thử lại.",
  onRetry: (() -> Unit)? = null,
) {
  Column(modifier.padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("⚠️", fontSize = 24.sp)
    Text(message, color = Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 32.dp))
    if (onRetry != null) TvButton(onClick = onRetry, label = "Thử lại", variant = ButtonVariant.OUTLINE)
  }
}

@Composable
fun ProgressLine(fraction: Float, height: Dp, modifier: Modifier = Modifier) {
  Box(modifier.height(height).background(Color.White.copy(alpha = 0.3f), RoundedCornerShape(2.dp))) {
    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(Accent, RoundedCornerShape(2.dp)))
  }
}
