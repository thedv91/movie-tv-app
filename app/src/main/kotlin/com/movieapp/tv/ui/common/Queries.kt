package com.movieapp.tv.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.data.cache.Loadable
import com.movieapp.tv.data.cache.Query

/** A query's current state plus the action behind a "Thử lại" button. */
class QueryUi<T>(val state: Loadable<T>, val retry: () -> Unit) {
  val data: T? get() = (state as? Loadable.Ready<T>)?.data
  val isLoading: Boolean get() = state is Loadable.Loading
  val isError: Boolean get() = state is Loadable.Failed
}

/**
 * Collects a query keyed by [Query.key]. The first frame draws whatever the cache
 * already holds, so returning to a screen or a warm cold start never flashes a
 * skeleton over data that exists.
 */
@Composable
fun <T : Any> rememberQuery(query: Query<T>, enabled: Boolean = true): QueryUi<T> {
  val cache = LocalAppContainer.current.queryCache
  var attempt by remember { mutableIntStateOf(0) }
  if (!enabled) return QueryUi(Loadable.Loading) {}
  // collectAsState keeps its last value when the flow changes, so without key() a new
  // query (another source, another slug) would keep showing the previous query's data.
  val state = key(query.key, attempt) {
    remember { cache.observe(query) }.collectAsState(remember { cache.snapshot(query) }).value
  }
  return QueryUi(state) { attempt++ }
}
