package com.movieapp.tv.data.trending

import com.movieapp.tv.data.source.MovieSource
import com.movieapp.tv.data.source.fetchDetail
import com.movieapp.tv.data.tryOrNull
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.SourceId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Written by update.sh in the thedv91/movie-trending repo from Netflix's weekly Top 10 for Vietnam. */
const val TRENDING_FEED_URL = "https://raw.githubusercontent.com/thedv91/movie-trending/main/trending.json"

enum class TrendingCategory {
  @SerialName("films") FILMS,
  @SerialName("tv") TV,
}

/** One chart position. [slugs] is keyed by [SourceId.id] and holds only the sources that carry the title. */
@Serializable
data class TrendingEntry(val category: TrendingCategory, val rank: Int, val slugs: Map<String, String>)

@Serializable
data class TrendingFeed(val items: List<TrendingEntry>)

/** A title's place in the chart. */
@Serializable
data class ChartPosition(val category: TrendingCategory, val rank: Int)

/**
 * Each source's slug for a charted title, mapped to its place, so a card from any source can
 * show its rank without a detail request. Two sources rarely give different titles one slug;
 * when they do, the card of the other title shows a rank that is not its own.
 */
fun TrendingFeed.positionsBySlug(): Map<String, ChartPosition> =
  items.flatMap { entry -> entry.slugs.values.map { slug -> slug to ChartPosition(entry.category, entry.rank) } }.toMap()

/** A title with its chart position, which stays the chart's own when a title no source can serve is left out. */
@Serializable
data class RankedMovie(val rank: Int, val movie: Movie)

private val feedJson = Json { ignoreUnknownKeys = true }

fun parseTrendingFeed(text: String): TrendingFeed = feedJson.decodeFromString(TrendingFeed.serializer(), text)

/**
 * The title from the first source in [chain] that carries it and answers, each source asked
 * with its own slug. Sources give one title different slugs ("the-body" on KKPhim is
 * "the-xac" on VSMov), so a slug is never tried on another source, which the detail
 * fallback chain would do.
 */
suspend fun TrendingEntry.resolveOn(chain: List<MovieSource>): Movie? =
  chain.firstNotNullOfOrNull { source ->
    slugs[source.id.id]?.let { slug -> tryOrNull { fetchDetail(source, slug)?.movie } }
  }
