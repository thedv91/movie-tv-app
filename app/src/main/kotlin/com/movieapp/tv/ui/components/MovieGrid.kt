package com.movieapp.tv.ui.components

import com.movieapp.tv.ui.common.requestFocusIfAttached
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.ui.common.CenteredBringIntoViewSpec
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.theme.Muted

private const val PAGE_PADDING = 16
private const val COLUMN_GAP = 12
private const val COLUMNS = 5

/**
 * A five-column grid of cards for list, filter and similar pages. The first card takes
 * focus when nothing was focused before; the focused row is centred.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MovieGrid(
  items: List<Movie>,
  isLoading: Boolean,
  isError: Boolean,
  onRetry: () -> Unit,
  actions: CardActions,
  focusMemory: FocusMemory,
  takeInitialFocus: Boolean = true,
) {
  val screenWidth = LocalConfiguration.current.screenWidthDp
  val cardWidth = ((screenWidth - 2 * PAGE_PADDING - (COLUMNS - 1) * COLUMN_GAP) / COLUMNS).dp
  val cardHeight = cardWidth * 1.5f

  if (isLoading) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(COLUMNS),
      contentPadding = PaddingValues(start = PAGE_PADDING.dp, end = PAGE_PADDING.dp, bottom = 32.dp),
      horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP.dp),
      verticalArrangement = Arrangement.spacedBy(COLUMN_GAP.dp),
      userScrollEnabled = false,
    ) {
      items(10) { SkeletonCard(width = cardWidth, height = cardHeight) }
    }
    return
  }
  if (isError) {
    val retryFocus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
      Text("Không thể tải nội dung", color = Muted, fontSize = 16.sp)
      TvButton(onClick = onRetry, label = "Thử lại", variant = ButtonVariant.SECONDARY, modifier = Modifier.focusRequester(retryFocus))
    }
    LaunchedEffect(Unit) { retryFocus.requestFocusIfAttached() }
    return
  }
  if (items.isEmpty()) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text("Không có phim nào", color = Muted, fontSize = 16.sp)
    }
    return
  }

  val firstCard = remember { FocusRequester() }
  LaunchedEffect(items.firstOrNull()?.id) {
    if (takeInitialFocus && focusMemory.current == null) firstCard.requestFocusIfAttached()
  }
  CompositionLocalProvider(LocalBringIntoViewSpec provides CenteredBringIntoViewSpec) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(COLUMNS),
      state = rememberLazyGridState(),
      contentPadding = PaddingValues(start = PAGE_PADDING.dp, end = PAGE_PADDING.dp, top = 8.dp, bottom = 32.dp),
      horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP.dp),
      verticalArrangement = Arrangement.spacedBy(COLUMN_GAP.dp),
    ) {
      itemsIndexed(items, key = { index, movie -> "${movie.id}:$index" }, contentType = { _, _ -> "card" }) { index, movie ->
        MovieCard(
          movie = movie,
          progress = actions.progress(movie),
          onClick = { actions.select(movie) },
          onDwell = { actions.dwell(movie) },
          focusMemory = focusMemory,
          focusKey = "grid:${movie.id}",
          width = cardWidth,
          imageHeight = cardHeight,
          modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier,
        )
      }
    }
  }
}
