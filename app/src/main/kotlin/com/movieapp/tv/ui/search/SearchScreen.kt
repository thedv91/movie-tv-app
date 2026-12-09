package com.movieapp.tv.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Text
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.components.CardActions
import com.movieapp.tv.ui.components.ErrorState
import com.movieapp.tv.ui.components.MovieCard
import com.movieapp.tv.ui.components.SkeletonCard
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.theme.Muted

private const val MIN_QUERY_LENGTH = 2
private const val RESULT_COLUMNS = 5
private const val SKELETON_COUNT = 5
/** The chart's ten titles fill two rows. */
private const val CHART_SKELETON_COUNT = 10
private const val COLUMN_GAP = 11
/**
 * Keyboard on the left, results on the right. A search runs when the viewer presses the search
 * key or a voice search ends. Until one has run, the right side shows this week's most-watched
 * series.
 */
@Composable
fun SearchScreen(navigate: (NavKey) -> Unit) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()
  val actions = rememberCardActions(navigate)
  // Chart titles open on the source that resolved them, as on Home.
  val chartActions = rememberCardActions(navigate, pinSource = true)

  var query by rememberSaveable { mutableStateOf("") }
  var submittedQuery by rememberSaveable { mutableStateOf("") }
  // Focus jumps to the first result after a search, but not after a source switch:
  // the viewer is still on the rail, comparing catalogues.
  var focusFirstResult by remember { mutableStateOf(false) }

  fun submit(text: String) {
    if (text.length < MIN_QUERY_LENGTH) return
    submittedQuery = text
    focusFirstResult = true
  }

  val voice = rememberVoiceSearch(onInterim = { query = it }, onFinal = { query = it; submit(it) })
  val enabled = submittedQuery.length >= MIN_QUERY_LENGTH
  val search = rememberQuery(container.movies.search(submittedQuery, lead), enabled = enabled)
  // Before a search the screen shows the feed's first chart, the one Home lists first.
  val chartFeed = rememberQuery(container.movies.trendingFeed(), enabled = !enabled)
  val chartList = chartFeed.data?.lists?.firstOrNull()
  val chart = chartList?.let { rememberQuery(container.movies.trending(it.id, lead), enabled = !enabled) }
  // Until the feed names its first chart, the feed's own loading and failure stand for the chart's.
  val chartState = chart ?: chartFeed
  val items = search.data?.items.orEmpty()
  val isFetching = enabled && search.isLoading
  val showResults = enabled && !isFetching && !search.isError && items.isNotEmpty()

  val firstKey = remember { FocusRequester() }
  val firstResult = remember { FocusRequester() }
  val focusMemory = rememberFocusMemory(resetKey = lead)
  LaunchedEffect(Unit) { if (focusMemory.current == null) firstKey.requestFocusIfAttached() }
  LaunchedEffect(showResults, focusFirstResult, items.firstOrNull()?.id) {
    if (showResults && focusFirstResult) firstResult.requestFocusIfAttached()
  }

  Row(Modifier.fillMaxSize()) {
    Column(Modifier.width(350.dp).padding(start = 28.dp, end = 12.dp, top = 40.dp)) {
      TvKeyboard(
        query = query,
        onKeyPress = { query += it },
        onBackspace = { query = query.dropLast(1) },
        onSearch = { submit(query) },
        onVoice = if (voice.isAvailable) voice::toggle else null,
        isListening = voice.isListening,
        firstKeyFocus = firstKey,
      )
      voice.errorMessage?.let { Text(it, fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 8.dp)) }
    }

    BoxWithConstraints(Modifier.weight(1f).fillMaxSize()) {
      val horizontalPadding = 30.dp
      val cardWidth = (maxWidth - horizontalPadding * 2 - (COLUMN_GAP * (RESULT_COLUMNS - 1)).dp) / RESULT_COLUMNS
      LazyVerticalGrid(
        columns = GridCells.Fixed(RESULT_COLUMNS),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = 40.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
      ) {
        if (!enabled) {
          if (chartList != null) {
            fullWidth("chartHeading") { Heading(chartList.title, chartList.description.ifEmpty { null }) }
          }
          if (chartState.isLoading) items(CHART_SKELETON_COUNT) { SkeletonCard(width = cardWidth, height = cardWidth * 1.5f) }
          if (chartState.isError) {
            fullWidth("chartError") { ErrorState(message = "Không thể tải bảng xếp hạng", onRetry = chartState.retry) }
          }
          items(chart?.data.orEmpty(), key = { "chart:${it.movie.id}" }, contentType = { "card" }) { entry ->
            ResultCard(entry.movie, chartActions, focusMemory, "chart:${entry.movie.id}", cardWidth, chartRank = entry.rank)
          }
        } else {
          fullWidth("heading") {
            val count = search.data?.pagination?.totalItems?.takeIf { showResults }
            Heading("Kết quả cho \"$submittedQuery\"", count?.let { "$it phim" })
          }
          if (isFetching) items(SKELETON_COUNT) { SkeletonCard(width = cardWidth, height = cardWidth * 1.5f) }
          if (search.isError) {
            fullWidth("error") { ErrorState(message = "Không tìm được lúc này. Vui lòng thử lại.", onRetry = search.retry) }
          }
          if (!isFetching && !search.isError && items.isEmpty()) {
            fullWidth("empty") { Text("Không có phim nào khớp", fontSize = 14.sp, color = Muted, modifier = Modifier.padding(vertical = 24.dp)) }
          }
          if (showResults) {
            itemsIndexed(items, key = { index, movie -> "${movie.id}:$index" }, contentType = { _, _ -> "card" }) { index, movie ->
              ResultCard(
                movie,
                actions,
                focusMemory,
                "search:${movie.id}",
                cardWidth,
                chartRank = actions.chartPosition(movie)?.rank,
                modifier = (if (index == 0) Modifier.focusRequester(firstResult) else Modifier)
                  .onFocusChanged { if (it.isFocused) focusFirstResult = false },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun Heading(title: String, detail: String?) {
  Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    if (detail != null) Text(detail, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(bottom = 2.dp))
  }
}

@Composable
private fun ResultCard(
  movie: Movie,
  actions: CardActions,
  focusMemory: FocusMemory,
  focusKey: String,
  width: Dp,
  chartRank: Int?,
  modifier: Modifier = Modifier,
) {
  MovieCard(
    movie = movie,
    progress = actions.progress(movie),
    onClick = { actions.select(movie) },
    onDwell = { actions.dwell(movie) },
    focusMemory = focusMemory,
    focusKey = focusKey,
    width = width,
    imageHeight = width * 1.5f,
    chartRank = chartRank,
    modifier = modifier,
  )
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
  item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}
