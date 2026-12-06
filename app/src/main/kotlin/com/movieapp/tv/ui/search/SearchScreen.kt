package com.movieapp.tv.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Text
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.components.ErrorState
import com.movieapp.tv.ui.components.MovieCard
import com.movieapp.tv.ui.components.SkeletonCard
import com.movieapp.tv.ui.components.SourceSwitcher
import com.movieapp.tv.ui.theme.Muted

private const val MIN_QUERY_LENGTH = 2
private const val SKELETON_COUNT = 4

@Composable
fun SearchScreen(navigate: (NavKey) -> Unit) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()
  val actions = rememberCardActions(navigate)

  var query by rememberSaveable { mutableStateOf("") }
  var submittedQuery by rememberSaveable { mutableStateOf("") }
  // Focus jumps to the first result after a search, but not after a source switch:
  // the viewer is still on the switcher, comparing catalogues.
  var focusFirstResult by remember { mutableStateOf(false) }

  fun submit(text: String) {
    if (text.length < MIN_QUERY_LENGTH) return
    submittedQuery = text
    focusFirstResult = true
  }

  val voice = rememberVoiceSearch(onInterim = { query = it }, onFinal = { query = it; submit(it) })
  val enabled = submittedQuery.length >= MIN_QUERY_LENGTH
  val search = rememberQuery(container.movies.search(submittedQuery, lead), enabled = enabled)
  val items = search.data?.items.orEmpty()
  val isFetching = enabled && search.isLoading
  val showEmpty = enabled && !isFetching && !search.isError && items.isEmpty()
  val showResults = enabled && !isFetching && !search.isError && items.isNotEmpty()

  val firstKey = remember { FocusRequester() }
  val firstResult = remember { FocusRequester() }
  val focusMemory = rememberFocusMemory()
  LaunchedEffect(Unit) { if (focusMemory.current == null) firstKey.requestFocusIfAttached() }
  LaunchedEffect(showResults, focusFirstResult, items.firstOrNull()?.id) {
    if (showResults && focusFirstResult) firstResult.requestFocusIfAttached()
  }

  Row(Modifier.fillMaxSize()) {
    Column(Modifier.width(460.dp).padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
      Text("Tìm Kiếm", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 24.dp))
      TvKeyboard(
        query = query,
        onKeyPress = { query += it },
        onBackspace = { query = query.dropLast(1) },
        onSearch = { submit(query) },
        onVoice = if (voice.isAvailable) voice::toggle else null,
        isListening = voice.isListening,
        firstKeyFocus = firstKey,
      )
      voice.errorMessage?.let { Text(it, fontSize = 14.sp, color = Muted) }
    }

    LazyVerticalGrid(
      columns = GridCells.Adaptive(172.dp),
      modifier = Modifier.weight(1f).fillMaxSize(),
      contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 32.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      fullWidth("source") {
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Nguồn", fontSize = 14.sp, color = Muted, modifier = Modifier.padding(end = 8.dp))
          SourceSwitcher()
        }
      }
      if (isFetching) {
        items(SKELETON_COUNT) { SkeletonCard() }
      }
      if (enabled && search.isError) {
        fullWidth("error") { ErrorState(message = "Search unavailable. Please try again.", onRetry = search.retry) }
      }
      if (showEmpty) {
        fullWidth("empty") {
          Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
            Text("No results for \"$submittedQuery\"", fontSize = 14.sp, color = Muted)
          }
        }
      }
      if (showResults) {
        fullWidth("count") {
          Text("${search.data?.pagination?.totalItems ?: 0} results for \"$submittedQuery\"", fontSize = 14.sp, color = Muted)
        }
        itemsIndexed(items, key = { index, movie -> "${movie.id}:$index" }, contentType = { _, _ -> "card" }) { index, movie ->
          MovieCard(
            movie = movie,
            progress = actions.progress(movie),
            onClick = { actions.select(movie) },
            onDwell = { actions.dwell(movie) },
            focusMemory = focusMemory,
            focusKey = "search:${movie.id}",
            modifier = (if (index == 0) Modifier.focusRequester(firstResult) else Modifier)
              .onFocusChanged { if (it.isFocused) focusFirstResult = false },
          )
        }
      }
    }
  }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
  item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}
