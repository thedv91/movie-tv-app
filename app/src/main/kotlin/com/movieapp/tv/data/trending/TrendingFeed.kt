package com.movieapp.tv.data.trending

import com.movieapp.tv.data.source.MovieSource
import com.movieapp.tv.data.source.fetchDetail
import com.movieapp.tv.data.tryOrNull
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.SourceId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject

/** Written by update.sh in the thedv91/movie-trending repo from Netflix's Top 10 charts. */
const val TRENDING_FEED_URL = "https://raw.githubusercontent.com/thedv91/movie-trending/main/trending.json"

/** One chart position. [slugs] is keyed by [SourceId.id] and holds only the sources that carry the title. */
@Serializable
data class TrendingEntry(val rank: Int, val slugs: Map<String, String> = emptyMap())

/**
 * One chart, drawn as one row on Home and one tab on the Top screen. [id] keys caches and
 * focus. [badges] puts the chart's ranks on movie cards and the detail page.
 */
@Serializable
data class TrendingList(
  val id: String,
  val title: String,
  val shortTitle: String = "",
  val description: String = "",
  val badges: Boolean = false,
  val items: List<TrendingEntry> = emptyList(),
) {
  val tabTitle: String get() = shortTitle.ifEmpty { title }
}

/** The charts in the order the app shows them; the feed decides which charts exist. */
@Serializable
data class TrendingFeed(val lists: List<TrendingList>)

/** A title's place in a chart that shows badges, with that chart's [label]. */
@Serializable
data class ChartPosition(val rank: Int, val label: String)

/**
 * Each source's slug for a title in a badge chart, mapped to its place, so a card from any
 * source can show its rank without a detail request. A title in two badge charts keeps the
 * place in the one listed first. Two sources rarely give different titles one slug; when
 * they do, the card of the other title shows a rank that is not its own.
 */
fun TrendingFeed.positionsBySlug(): Map<String, ChartPosition> = buildMap {
  lists.filter { it.badges }.forEach { list ->
    list.items.forEach { entry ->
      entry.slugs.values.forEach { slug -> putIfAbsent(slug, ChartPosition(entry.rank, list.tabTitle)) }
    }
  }
}

/** A title with its chart position, which stays the chart's own when a title no source can serve is left out. */
@Serializable
data class RankedMovie(val rank: Int, val movie: Movie)

private val feedJson = Json { ignoreUnknownKeys = true }

/**
 * Reads each list on its own, so a list the app cannot read is dropped instead of failing every
 * row. A repeated id would give two Home rows one lazy-list key, which crashes, so only the
 * first list with an id is kept.
 */
fun parseTrendingFeed(text: String): TrendingFeed {
  val lists = feedJson.parseToJsonElement(text).jsonObject["lists"] as? JsonArray
    ?: throw IllegalArgumentException("Trending feed has no lists")
  return TrendingFeed(
    lists
      .mapNotNull { element -> tryOrNull { feedJson.decodeFromJsonElement(TrendingList.serializer(), element) } }
      .filter { it.id.isNotBlank() }
      .distinctBy { it.id },
  )
}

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
