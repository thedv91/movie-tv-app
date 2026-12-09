package com.movieapp.tv.data

import com.movieapp.tv.data.cache.Query
import com.movieapp.tv.data.cache.QueryCache
import com.movieapp.tv.data.source.HttpJson
import com.movieapp.tv.data.source.MovieSource
import com.movieapp.tv.data.source.QueryParams
import com.movieapp.tv.data.source.fetchDetail
import com.movieapp.tv.data.source.fetchVsmovSubtitles
import com.movieapp.tv.data.source.fromSources
import com.movieapp.tv.data.source.isVsmovEmbed
import com.movieapp.tv.data.source.ledBy
import com.movieapp.tv.data.subtitle.parseSubtitleCues
import com.movieapp.tv.data.trending.ChartPosition
import com.movieapp.tv.data.trending.RankedMovie
import com.movieapp.tv.data.trending.TRENDING_FEED_URL
import com.movieapp.tv.data.trending.TrendingFeed
import com.movieapp.tv.data.trending.parseTrendingFeed
import com.movieapp.tv.data.trending.positionsBySlug
import com.movieapp.tv.data.trending.resolveOn
import com.movieapp.tv.domain.Category
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.PagedMovies
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.SubtitleCue
import com.movieapp.tv.domain.SubtitleTrack
import com.movieapp.tv.domain.WatchProgress
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

private const val MINUTE_MS = 60_000L

/** KKPhim caps `limit` at 64, so 100 results take two pages of 50. NguonC ignores `limit`. */
private const val SEARCH_PAGE_SIZE = 50
private val SEARCH_PAGES = listOf(1, 2)

/** Detail requests the chart rows of one lead source run at once; see chartDetailPermits. */
private const val CHART_DETAIL_CONCURRENCY = 8

/** A Continue Watching entry: the title resolved on the source its progress was recorded on. */
data class InProgressItem(val movie: Movie, val progress: WatchProgress)

/**
 * Every catalogue read goes through here, keyed by the source that leads the fallback
 * chain. Freshness windows: featured and list rows 5 minutes, genre and country lists
 * 10, detail 5, search 2, trending 30.
 */
class MovieRepository(
  private val sources: List<MovieSource>,
  private val cache: QueryCache,
  private val http: HttpJson,
) {
  fun featured(lead: SourceId): Query<List<Movie>> = featuredQuery(lead)

  fun genres(lead: SourceId): Query<List<Category>> =
    Query("genres:${lead.id}", 10 * MINUTE_MS, ListSerializer(Category.serializer())) {
      fromSources(sources.ledBy(lead), List<Category>::isEmpty) { it.genres?.invoke() }
    }

  fun countries(lead: SourceId): Query<List<Category>> =
    Query("countries:${lead.id}", 10 * MINUTE_MS, ListSerializer(Category.serializer())) {
      fromSources(sources.ledBy(lead), List<Category>::isEmpty) { it.countries?.invoke() }
    }

  fun genreMovies(slug: String, lead: SourceId, params: QueryParams = emptyMap()): Query<PagedMovies> =
    Query("genreMovies:$slug:${params.toKey()}:${lead.id}", 5 * MINUTE_MS, PagedMovies.serializer()) {
      fromSources(sources.ledBy(lead), ::isEmptyPage) { source -> source.genreMovies?.invoke(slug, params) }
    }

  fun list(slug: String, lead: SourceId, params: QueryParams = emptyMap()): Query<PagedMovies> =
    Query("list:$slug:${params.toKey()}:${lead.id}", 5 * MINUTE_MS, PagedMovies.serializer()) {
      fromSources(sources.ledBy(lead), ::isEmptyPage) { source -> source.list?.invoke(slug, params) }
    }

  fun movie(slug: String, lead: SourceId): Query<Movie> = movieQuery(slug, lead)

  /** The charts the feed lists, in display order. Persisted, so Home lays out its chart rows on a cold start. */
  fun trendingFeed(): Query<TrendingFeed> = trendingFeedQuery

  /**
   * One chart of the feed, in chart order. Each title opens on the first source in the chain
   * that carries it and answers, so its card is pinned to that source. A title no source can
   * serve is left out of the row; a row left with no title, or a chart the feed no longer
   * lists, fails, so the screen offers a retry instead of hiding it.
   */
  fun trending(listId: String, lead: SourceId): Query<List<RankedMovie>> =
    Query("trending:$listId:${lead.id}", 30 * MINUTE_MS, ListSerializer(RankedMovie.serializer())) {
      val chain = sources.ledBy(lead)
      val list = cache.get(trendingFeedQuery).lists.find { it.id == listId } ?: throw NoSuchElementException("No chart $listId in the feed")
      val entries = list.items.sortedBy { it.rank }
      val ranked = coroutineScope {
        entries.map { entry ->
          // The row is persisted for cold starts and draws cards only; episode lists would bloat
          // the disk entry, and the detail screen loads its own copy.
          async { chartDetailPermits.getValue(lead).withPermit { entry.resolveOn(chain) }?.let { RankedMovie(entry.rank, it.copy(episodes = null)) } }
        }.awaitAll().filterNotNull()
          // Two seasons of one show resolve to one movie when a source keeps a single record for
          // it; the row keeps the better place, since screens key cards by movie id.
          .distinctBy { it.movie.id }
      }
      if (ranked.isEmpty()) throw NoSuchElementException("No trending title could be opened")
      ranked
    }

  /** Chart positions by slug, for the rank badge on any card. Built from the feed alone, so a badge costs no detail request. */
  fun chartPositions(): Query<Map<String, ChartPosition>> = chartPositionsQuery

  /** Called when a card gains focus, so the detail screen opens from cache. */
  fun prefetchMovie(slug: String, lead: SourceId) = cache.prefetch(movieQuery(slug, lead))

  /**
   * Search asks the lead source alone and never falls back: the search screen has its
   * own source switcher, and "no results" must mean that source has nothing. Both pages
   * come from that one source so two catalogues are never stitched together.
   */
  fun search(query: String, lead: SourceId): Query<PagedMovies> =
    Query("search:$query:${lead.id}", 2 * MINUTE_MS) {
      fromSources(sources.ledBy(lead).take(1), ::isEmptyPage) { source ->
        val search = source.search ?: return@fromSources null
        val pages = coroutineScope {
          SEARCH_PAGES.map { page ->
            async { search(mapOf("keyword" to query, "limit" to SEARCH_PAGE_SIZE.toString(), "page" to page.toString())) }
          }.awaitAll()
        }
        pages.first().copy(items = pages.flatMap { it.items })
      }
    }

  /**
   * Resolves each progress record against the source it was watched on, so the card,
   * its progress bar and resume agree on one movie id. Records that fail to resolve
   * are dropped; a title appears once, at its most recent record.
   */
  suspend fun inProgress(records: List<WatchProgress>, preferred: SourceId): List<InProgressItem> = coroutineScope {
    records.map { record ->
      async {
        val lead = SourceId.fromId(record.sourceId) ?: preferred
        tryOrNull { cache.get(movieQuery(record.movieSlug, lead)) }?.let { InProgressItem(it, record) }
      }
    }.awaitAll().filterNotNull().distinctBy { it.movie.slug }
  }

  /** Subtitle tracks served next to an episode's stream. Only VSMov embeds carry any. */
  suspend fun subtitleTracks(embedUrl: String): List<SubtitleTrack> {
    if (!isVsmovEmbed(embedUrl)) return emptyList()
    return cache.get(Query("subtitles:$embedUrl", 10 * MINUTE_MS) { fetchVsmovSubtitles(http, embedUrl) })
  }

  suspend fun subtitleCues(url: String): List<SubtitleCue> =
    cache.get(Query("cues:$url", Long.MAX_VALUE) { parseSubtitleCues(http.getText(url)) })

  /**
   * Caps the detail requests the chart rows of one lead source make together. Home opens all
   * charts at once, some forty titles long, and NguonC answers an HTML error page instead of
   * JSON when it gets about twenty requests at a time, so an unbounded burst drops titles from
   * the rows. The cache never cancels a fetch, so one cap shared by every lead would leave the
   * rows of a newly picked source queued behind the previous source's requests.
   */
  private val chartDetailPermits = SourceId.entries.associateWith { Semaphore(CHART_DETAIL_CONCURRENCY) }

  /** Shared by every chart row, so the feed is downloaded once. */
  private val trendingFeedQuery =
    Query("trendingFeed", 30 * MINUTE_MS, TrendingFeed.serializer()) { parseTrendingFeed(http.getText(TRENDING_FEED_URL)) }

  private val chartPositionsQuery =
    Query("chartPositions", 30 * MINUTE_MS, MapSerializer(String.serializer(), ChartPosition.serializer())) {
      cache.get(trendingFeedQuery).positionsBySlug()
    }

  private fun featuredQuery(lead: SourceId) =
    Query("featured:${lead.id}", 5 * MINUTE_MS, ListSerializer(Movie.serializer())) {
      fromSources(sources.ledBy(lead), ::isEmptyPage) { it.home?.invoke() }.items
    }

  private fun movieQuery(slug: String, lead: SourceId) = Query("movie:$slug:${lead.id}", 5 * MINUTE_MS) {
    fromSources(sources.ledBy(lead), { it.movie == null }) { fetchDetail(it, slug) }.movie
      ?: throw NoSuchElementException("Movie not found")
  }
}

private fun isEmptyPage(page: PagedMovies) = page.items.isEmpty()

private fun QueryParams.toKey(): String = entries.sortedBy { it.key }.joinToString("&") { "${it.key}=${it.value}" }
