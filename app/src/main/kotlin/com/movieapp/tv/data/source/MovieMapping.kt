package com.movieapp.tv.data.source

import com.movieapp.tv.domain.EpisodeServer
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.Taxon

/** OPhim serves bare image paths; a relative url left after a source's own mapping is resolved against this host. */
private const val OPHIM_CDN_IMAGE = "https://img.ophim.live/uploads/movies/"

private val HTML_TAG = Regex("<[^>]*>")

fun stripHtml(html: String): String = html.replace(HTML_TAG, "").trim()

fun resolveImageUrl(path: String): String = when {
  path.isEmpty() -> ""
  path.startsWith("http") -> path
  else -> OPHIM_CDN_IMAGE + path
}

/** Every source's status vocabulary folded onto the three the UI knows. */
fun toStatus(status: String?): MovieStatus = when (status) {
  "completed" -> MovieStatus.COMPLETED
  "trailer" -> MovieStatus.TRAILER
  else -> MovieStatus.UPDATING
}

/**
 * Builds a [Movie] after a source adapter has normalised its fields. Either image may
 * stand in for the other: KKPhim's home sends the portrait image only, and an empty
 * string is as blank as a missing one. The stand-in has the wrong orientation, which
 * the UI crops.
 */
fun movieOf(
  id: String,
  slug: String,
  title: String,
  originalTitle: String,
  content: String?,
  type: MovieType,
  status: MovieStatus,
  portrait: String?,
  landscape: String?,
  quality: String?,
  language: String?,
  duration: String?,
  year: Int,
  views: Long,
  tmdbRating: Double?,
  genres: List<Taxon>,
  countries: List<Taxon>,
  episodeTotal: String?,
  episodeCurrent: String?,
  episodes: List<EpisodeServer>?,
): Movie = Movie(
  id = id,
  slug = slug,
  title = title,
  originalTitle = originalTitle,
  synopsis = stripHtml(content.orEmpty()),
  type = type,
  status = status,
  thumbUrl = resolveImageUrl(firstNonEmpty(portrait, landscape)),
  posterUrl = resolveImageUrl(firstNonEmpty(landscape, portrait)),
  quality = quality.orEmpty(),
  language = language.orEmpty(),
  duration = duration.orEmpty(),
  releaseYear = year,
  viewCount = views,
  tmdbRating = tmdbRating,
  genres = genres,
  countries = countries,
  episodeTotal = episodeTotal.orEmpty(),
  episodeCurrent = episodeCurrent.orEmpty(),
  episodes = episodes,
)

private fun firstNonEmpty(vararg values: String?): String = values.firstOrNull { !it.isNullOrEmpty() }.orEmpty()
