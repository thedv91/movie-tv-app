package com.movieapp.tv.ui.detail

import com.movieapp.tv.data.store.isFinished
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.WatchProgress
import kotlin.math.ceil

/**
 * What the detail page's main button plays. [startPosition] above 0 starts there without the
 * player's resume question; [fromStart] starts at 0 and ignores the saved position.
 */
data class PlayAction(
  val label: String,
  val episode: Episode,
  val serverName: String,
  val startPosition: Double = 0.0,
  val fromStart: Boolean = false,
  /** True when the button resumes, so the page offers starting the same episode over beside it. */
  val isResume: Boolean = false,
)

/**
 * Picks the main button from the viewer's newest record for [movie]:
 * - no record: the first episode of [serverName]'s list;
 * - an unfinished record: resume that episode where it stopped;
 * - a finished record with an episode after it: that next episode;
 * - a finished last episode, or a finished film: watch again from the first episode.
 *
 * Only records saved on [movie]'s source count, or records saved before progress tracked its
 * source: episode slugs differ between sources, so another source's record could name an
 * episode that is not this one. Null when [serverName] lists no episode.
 */
fun playAction(movie: Movie, serverName: String, records: Collection<WatchProgress>): PlayAction? {
  val servers = movie.episodes.orEmpty()
  val server = servers.firstOrNull { it.serverName == serverName } ?: servers.firstOrNull()
  val first = server?.episodes?.firstOrNull() ?: return null
  val isFilm = movie.type == MovieType.SINGLE

  val sourceId = movie.sourceId?.id
  val latest = records
    .filter { it.movieId == movie.id && (it.sourceId == null || it.sourceId == sourceId) }
    .mapNotNull { record ->
      // The record's own server first, so resuming keeps the audio the viewer chose.
      val recordServer = servers.firstOrNull { it.serverName == record.serverName && it.episodes.any { e -> e.slug == record.episodeSlug } }
        ?: server.takeIf { it.episodes.any { e -> e.slug == record.episodeSlug } }
      recordServer?.let { Triple(record, it, it.episodes.indexOfFirst { e -> e.slug == record.episodeSlug }) }
    }
    .maxByOrNull { it.first.updatedAt }
    ?: return PlayAction(if (isFilm) "Xem phim" else "Xem ${episodeLabel(first.name)}", first, server.serverName)

  val (record, recordServer, index) = latest
  val episode = recordServer.episodes[index]
  if (!record.isFinished()) {
    val remaining = record.remainingMinutes()?.let { " · còn $it phút" }.orEmpty()
    val label = if (isFilm) "Tiếp tục xem$remaining" else "Tiếp tục ${episodeLabel(episode.name)}$remaining"
    return PlayAction(label, episode, recordServer.serverName, startPosition = record.positionSeconds, isResume = true)
  }
  val next = recordServer.episodes.getOrNull(index + 1)
  if (next != null) return PlayAction("Xem ${episodeLabel(next.name)}", next, recordServer.serverName)
  val restart = recordServer.episodes.first()
  return PlayAction(if (isFilm) "Xem lại" else "Xem lại từ ${episodeLabel(restart.name)}", restart, recordServer.serverName, fromStart = true)
}

private fun WatchProgress.remainingMinutes(): Int? =
  if (durationSeconds <= 0) null else ceil((durationSeconds - positionSeconds).coerceAtLeast(0.0) / 60).toInt().coerceAtLeast(1)

private val EPISODE_NUMBER = Regex("""^(?:tập\s*)?0*(\d+)$""", RegexOption.IGNORE_CASE)

/** "tập 3" for the names sources give a numbered episode ("3", "03", "Tập 03"); any other name ("Full") as it is. */
fun episodeLabel(name: String): String = EPISODE_NUMBER.find(name.trim())?.let { "tập ${it.groupValues[1]}" } ?: name.trim()
