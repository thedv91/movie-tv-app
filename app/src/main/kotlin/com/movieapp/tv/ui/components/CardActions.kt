package com.movieapp.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import com.movieapp.tv.DetailRoute
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.fractionWatchedByMovie

/** What every movie card needs from its screen: where a press goes, what to prefetch when focus rests, and its progress bar. */
class CardActions(
  val select: (Movie) -> Unit,
  val dwell: (Movie) -> Unit,
  val progress: (Movie) -> Float?,
)

/**
 * [pinSource] opens and prefetches a title on the source its card came from instead of
 * the preferred one; Continue Watching cards carry the source their progress was
 * recorded on.
 */
@Composable
fun rememberCardActions(navigate: (NavKey) -> Unit, pinSource: Boolean = false): CardActions {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()
  val profileId by container.session.activeProfileId.collectAsState()
  val progress by container.session.progress.collectAsState()
  val fractions = remember(progress, profileId) { progress.fractionWatchedByMovie(profileId) }
  return remember(navigate, pinSource, lead, fractions) {
    CardActions(
      select = { movie -> navigate(DetailRoute(movie.slug, if (pinSource) movie.sourceId?.id else null)) },
      dwell = { movie -> container.movies.prefetchMovie(movie.slug, (if (pinSource) movie.sourceId else null) ?: lead) },
      progress = { movie -> fractions[movie.id] },
    )
  }
}
