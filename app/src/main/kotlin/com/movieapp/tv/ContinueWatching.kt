package com.movieapp.tv

import com.movieapp.tv.data.InProgressItem
import com.movieapp.tv.data.MovieRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The Continue Watching row. It lives outside the Home screen so the row keeps its
 * titles while the viewer is on another screen, and Back never shows a skeleton.
 */
class ContinueWatching(
  private val session: Session,
  private val movies: MovieRepository,
  private val scope: CoroutineScope,
) {
  /** Null until the first load for the current profile finishes. */
  private val _items = MutableStateFlow<List<InProgressItem>?>(null)
  val items: StateFlow<List<InProgressItem>?> = _items.asStateFlow()

  private var loadedFor: String? = null
  private var job: Job? = null

  /** Reloads from storage; a change of profile shows the loading state again. */
  fun refresh() {
    val profileId = session.activeProfileId.value
    if (loadedFor != profileId) _items.value = null
    loadedFor = profileId
    job?.cancel()
    job = scope.launch {
      session.reloadProgress()
      _items.value = movies.inProgress(session.unfinishedProgress(), session.preferredSource.value)
    }
  }
}
