package com.movieapp.tv.data.source

import com.movieapp.tv.domain.Category
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.EpisodeServer
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.PagedMovies
import com.movieapp.tv.domain.Pagination
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.Taxon
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private const val KKPHIM_BASE_URL = "https://phimapi.com/v1/api"

/** KKPhim's image paths already carry `uploads/movies/...`, so this prefix stops at the host. */
private const val KKPHIM_CDN_IMAGE = "https://phimimg.com/"

/**
 * KKPhim mirrors OPhim's routes and response shapes. The image host, the swapped
 * meaning of `thumb_url`/`poster_url` and the `ongoing` status spelling are its only
 * divergences.
 */
fun kkphimSource(http: HttpJson): MovieSource {
  suspend fun get(path: String, params: QueryParams = emptyMap()) = http.getJson(KKPHIM_BASE_URL, path, params)
  return MovieSource(
    id = SourceId.KKPHIM,
    search = { params -> kkphimList(get("tim-kiem", params)) },
    genres = { kkphimCategories(get("the-loai")) },
    genreMovies = { slug, params -> kkphimList(get("the-loai/$slug", params)) },
    list = { slug, params -> kkphimList(get("danh-sach/$slug", params)) },
    home = { kkphimList(get("home")) },
    countries = { kkphimCategories(get("quoc-gia")) },
    countryMovies = { slug, params -> kkphimList(get("quoc-gia/$slug", params)) },
    detail = { slug -> get("phim/$slug").obj()?.obj("data")?.obj("item")?.let(::kkphimMovie) },
  )
}

internal fun kkphimList(payload: JsonElement): PagedMovies {
  val data = payload.obj()?.obj("data")
  val pagination = data?.obj("params")?.obj("pagination")
  return PagedMovies(
    title = data?.str("titlePage").orEmpty(),
    items = data?.array("items").orEmpty().mapNotNull { it.obj()?.let(::kkphimMovie) },
    pagination = Pagination(
      totalItems = pagination?.num("totalItems")?.toInt() ?: 0,
      // The React Native build read `pageRanges` (the pager window, not the page count)
      // into totalPages. Kept so both builds page identically.
      totalPages = pagination?.num("pageRanges")?.toInt() ?: 0,
      currentPage = pagination?.num("currentPage")?.toInt() ?: 0,
      itemsPerPage = pagination?.num("totalItemsPerPage")?.toInt() ?: 0,
    ),
  )
}

internal fun kkphimCategories(payload: JsonElement): List<Category> =
  payload.obj()?.obj("data")?.array("items").orEmpty().mapNotNull { element ->
    val entry = element.obj() ?: return@mapNotNull null
    Category(id = entry.str("_id").orEmpty(), name = entry.str("name").orEmpty(), slug = entry.str("slug").orEmpty())
  }

/**
 * KKPhim names its two images the other way round from every other source: its
 * `poster_url` is the portrait artwork and `thumb_url` the landscape still
 * (500x750 against 780x439), so they are swapped here.
 */
internal fun kkphimMovie(item: JsonObject): Movie = movieOf(
  id = item.str("_id").orEmpty(),
  slug = item.str("slug").orEmpty(),
  title = item.str("name").orEmpty(),
  originalTitle = item.str("origin_name").orEmpty(),
  content = item.str("content"),
  type = if (item.str("type") == "series") MovieType.SERIES else MovieType.SINGLE,
  status = toStatus(item.str("status")),
  portrait = toAbsolute(item.str("poster_url")),
  landscape = toAbsolute(item.str("thumb_url")),
  quality = item.str("quality"),
  language = item.str("lang"),
  duration = item.str("time"),
  year = item.num("year")?.toInt() ?: 0,
  views = item.num("view")?.toLong() ?: 0,
  tmdbRating = item.obj("tmdb")?.num("vote_average"),
  genres = ophimTaxa(item.array("category")),
  countries = ophimTaxa(item.array("country")),
  episodeTotal = item.str("episode_total"),
  episodeCurrent = item.str("episode_current"),
  episodes = if (item.containsKey("episodes")) ophimEpisodes(item.array("episodes")) else null,
)

private fun toAbsolute(path: String?): String = when {
  path.isNullOrEmpty() -> ""
  path.startsWith("http") -> path
  else -> KKPHIM_CDN_IMAGE + path.trimStart('/')
}

private fun ophimTaxa(entries: List<JsonElement>): List<Taxon> = entries.mapNotNull { element ->
  val entry = element.obj() ?: return@mapNotNull null
  Taxon(id = entry.str("id").orEmpty(), name = entry.str("name").orEmpty(), slug = entry.str("slug").orEmpty())
}

private fun ophimEpisodes(servers: List<JsonElement>): List<EpisodeServer> = servers.mapNotNull { element ->
  val server = element.obj() ?: return@mapNotNull null
  EpisodeServer(
    serverName = server.str("server_name").orEmpty(),
    episodes = server.array("server_data").mapNotNull { episodeElement ->
      val episode = episodeElement.obj() ?: return@mapNotNull null
      Episode(
        name = episode.str("name").orEmpty(),
        slug = episode.str("slug").orEmpty(),
        filename = episode.str("filename").orEmpty(),
        streamUrl = episode.str("link_m3u8").orEmpty(),
        embedUrl = episode.str("link_embed").orEmpty(),
      )
    },
  )
}
