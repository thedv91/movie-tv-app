package com.movieapp.tv

import com.movieapp.tv.data.store.SubtitleStyleIds
import com.movieapp.tv.data.store.UserDataStore
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.WatchProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * App-wide viewer state: the lead source, the active profile, the subtitle style, and
 * an in-memory copy of the active profile's unfinished progress that feeds the
 * progress bars on cards.
 */
class Session(private val store: UserDataStore) {
  private val _preferredSource = MutableStateFlow(store.preferredSource())
  val preferredSource: StateFlow<SourceId> = _preferredSource.asStateFlow()

  private val _activeProfileId = MutableStateFlow(store.resolveActiveProfileId())
  val activeProfileId: StateFlow<String> = _activeProfileId.asStateFlow()

  private val _subtitleStyle = MutableStateFlow(store.subtitleStyle())
  val subtitleStyle: StateFlow<SubtitleStyleIds> = _subtitleStyle.asStateFlow()

  /** Keyed `{profileId}:{movieId}:{episodeSlug}`. */
  private val _progress = MutableStateFlow(loadProgress(_activeProfileId.value))
  val progress: StateFlow<Map<String, WatchProgress>> = _progress.asStateFlow()

  fun setPreferredSource(source: SourceId) {
    store.setPreferredSource(source)
    _preferredSource.value = source
  }

  fun setSubtitleStyle(style: SubtitleStyleIds) {
    store.setSubtitleStyle(style)
    _subtitleStyle.value = style
  }

  fun unfinishedProgress(): List<WatchProgress> = store.inProgress(_activeProfileId.value)

  fun savedProgress(movieId: String, episodeSlug: String): WatchProgress? =
    store.progress(_activeProfileId.value, movieId, episodeSlug)

  /** Every record of [movieId] for the active profile; [progress] holds unfinished records only. */
  fun movieProgress(movieId: String): List<WatchProgress> = store.movieProgress(_activeProfileId.value, movieId)

  fun saveProgress(progress: WatchProgress) {
    store.saveProgress(progress)
    _progress.update { it + (cacheKey(progress) to progress) }
  }

  /** Reloads the progress copy from storage, as the React Native build did each time Continue Watching loaded. */
  fun reloadProgress() {
    _progress.value = loadProgress(_activeProfileId.value)
  }

  private fun loadProgress(profileId: String) = store.inProgress(profileId).associateBy(::cacheKey)

  private fun cacheKey(progress: WatchProgress) = "${progress.profileId}:${progress.movieId}:${progress.episodeSlug}"
}

/**
 * Episode slugs differ per source (`full` on KKPhim, `tap-full` on VSMov), so a card
 * shows the most recent record for its movie id instead of guessing an episode.
 */
fun Map<String, WatchProgress>.fractionWatchedByMovie(profileId: String): Map<String, Float> =
  values.asSequence()
    .filter { it.profileId == profileId }
    .groupBy { it.movieId }
    .mapNotNull { (movieId, records) ->
      val latest = records.maxBy { it.updatedAt }
      // An unknown duration on the latest record shows no bar, even when an older record has one.
      if (latest.durationSeconds <= 0) null
      else movieId to (latest.positionSeconds / latest.durationSeconds).toFloat().coerceIn(0f, 1f)
    }
    .toMap()
