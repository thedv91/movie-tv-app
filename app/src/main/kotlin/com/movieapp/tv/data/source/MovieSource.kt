package com.movieapp.tv.data.source

import com.movieapp.tv.domain.Category
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.PagedMovies
import com.movieapp.tv.domain.SourceId
import kotlin.coroutines.cancellation.CancellationException

typealias QueryParams = Map<String, String>

/**
 * One upstream catalogue, mapped onto the app's own models. An endpoint left null
 * means the source has nothing equivalent, and the fallback chain skips it for that
 * call. [detail] answers null when the title is unknown to the source.
 */
class MovieSource(
  val id: SourceId,
  val search: (suspend (QueryParams) -> PagedMovies)? = null,
  val genres: (suspend () -> List<Category>)? = null,
  val genreMovies: (suspend (slug: String, QueryParams) -> PagedMovies)? = null,
  val list: (suspend (slug: String, QueryParams) -> PagedMovies)? = null,
  val home: (suspend () -> PagedMovies)? = null,
  val countries: (suspend () -> List<Category>)? = null,
  val countryMovies: (suspend (slug: String, QueryParams) -> PagedMovies)? = null,
  val detail: (suspend (slug: String) -> Movie?)? = null,
)

/**
 * Every source the app knows, in fallback order behind whichever source the viewer picked,
 * each with its API base urls (primary first, then mirrors; see [SourceApi]). Adding a source
 * takes an entry here, a [SourceId] entry and its adapter file.
 *
 * KKPhim exposes a direct HLS stream and VSMov's is derived from its embed url, so both play in
 * ExoPlayer. NguonC serves embed pages only, which the player shows in a WebView. A source whose
 * [SourceId] is not enabled stays out of the chain.
 */
fun movieSources(http: HttpJson): List<MovieSource> = listOf(
  kkphimSource(SourceApi(http, "https://phimapi.com/v1/api")),
  vsmovSource(SourceApi(http, "https://vsmov.com/api")),
  nguoncSource(SourceApi(http, "https://phim.nguonc.com/api", "https://nguonc.com/api")),
).filter { it.id.enabled }

/** The chain with the viewer's preferred source moved to the front. */
fun List<MovieSource>.ledBy(preferred: SourceId): List<MovieSource> =
  filter { it.id == preferred } + filter { it.id != preferred }

/**
 * The first usable answer from [sources], in priority order. [pick] returns null when
 * a source lacks the endpoint. A source counts as a miss when it lacks the endpoint,
 * throws, or answers with an empty result: an upstream that returns 200 and nothing
 * is as useless as one that is down. An empty answer from a reachable source is still
 * a truthful "no results", so it wins over rethrowing the last error.
 */
suspend fun <T : Any> fromSources(
  sources: List<MovieSource>,
  isEmpty: (T) -> Boolean,
  pick: suspend (MovieSource) -> T?,
): T {
  var lastError: Throwable? = null
  var lastEmpty: T? = null
  for (source in sources) {
    try {
      val value = pick(source) ?: continue
      if (!isEmpty(value)) return value
      lastEmpty = value
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      lastError = e
    }
  }
  return lastEmpty ?: throw (lastError ?: IllegalStateException("No movie source could serve this request"))
}

/** Detail answers wrapped so "unknown title" (empty) and "no endpoint" (null) stay distinct. */
data class DetailAnswer(val movie: Movie?)

suspend fun fetchDetail(source: MovieSource, slug: String): DetailAnswer? =
  source.detail?.let { detail -> DetailAnswer(detail(slug)?.copy(sourceId = source.id)) }
