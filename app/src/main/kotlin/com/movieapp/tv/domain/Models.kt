package com.movieapp.tv.domain

import kotlinx.serialization.Serializable

/**
 * The sources in the fallback chain, in default priority order. [id] is the value persisted in MMKV.
 * A source that is not [enabled] is left out of the switcher and the fallback chain, and [fromId]
 * does not return it, so a stored preference, a route or a progress record naming it falls back to
 * the viewer's preferred source.
 */
enum class SourceId(val id: String, val label: String, val enabled: Boolean = true) {
  KKPHIM("kkphim", "KKPhim"),
  VSMOV("vsmov", "VSMov"),
  // Off: NguonC publishes embed pages only, so none of its titles can play in the HLS player.
  NGUONC("nguonc", "NguonC", enabled = false);

  companion object {
    fun fromId(id: String?): SourceId? = entries.firstOrNull { it.id == id && it.enabled }
  }
}

enum class MovieType { SINGLE, SERIES }

enum class MovieStatus { COMPLETED, UPDATING, TRAILER }

@Serializable
data class Taxon(val id: String, val name: String, val slug: String)

@Serializable
data class Episode(
  val name: String,
  val slug: String,
  val filename: String,
  /** Direct HLS playlist; empty when the source publishes an embed page only. */
  val streamUrl: String,
  val embedUrl: String,
)

@Serializable
data class EpisodeServer(val serverName: String, val episodes: List<Episode>)

@Serializable
data class Movie(
  val id: String,
  val slug: String,
  val title: String,
  val originalTitle: String,
  val synopsis: String,
  val type: MovieType,
  val status: MovieStatus,
  /** Portrait artwork, for every source. */
  val thumbUrl: String,
  /** Landscape artwork, for every source. */
  val posterUrl: String,
  val quality: String,
  val language: String,
  val duration: String,
  val releaseYear: Int,
  val viewCount: Long,
  val tmdbRating: Double?,
  val genres: List<Taxon>,
  val countries: List<Taxon>,
  val episodeTotal: String,
  val episodeCurrent: String,
  /** Filled only by a detail request. */
  val episodes: List<EpisodeServer>? = null,
  /** The source that answered a detail request; ids and episode slugs differ per source. */
  val sourceId: SourceId? = null,
)

@Serializable
data class Pagination(val totalItems: Int, val totalPages: Int, val currentPage: Int, val itemsPerPage: Int)

@Serializable
data class PagedMovies(val title: String, val items: List<Movie>, val pagination: Pagination)

@Serializable
data class Category(val id: String, val name: String, val slug: String)

data class SubtitleTrack(val label: String, val language: String, val url: String)

data class SubtitleCue(val startSeconds: Double, val endSeconds: Double, val text: String)

/** Field names and JSON shape match what the React Native build stored in MMKV. */
@Serializable
data class Profile(val id: String, val name: String, val avatarUrl: String)

/** Field names and JSON shape match what the React Native build stored in MMKV. */
@Serializable
data class WatchProgress(
  val profileId: String,
  val movieId: String,
  val movieSlug: String,
  val episodeSlug: String,
  val serverName: String,
  /** Raw id as stored; absent on records saved before progress tracked its source. */
  val sourceId: String? = null,
  val positionSeconds: Double,
  /** 0 when the duration was not yet known. */
  val durationSeconds: Double,
  /** Unix milliseconds. */
  val updatedAt: Long,
)
