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

private const val VSMOV_BASE_URL = "https://vsmov.com/api"

private val WHITESPACE = Regex("\\s+")

/**
 * VSMov runs an OPhim-derived CMS: same endpoint paths and field names, but flatter
 * wrappers (`{items, pagination}`, `{movie, episodes}`) and loosely typed values. It
 * has no `home` endpoint.
 */
fun vsmovSource(http: HttpJson): MovieSource {
  suspend fun get(path: String, params: QueryParams = emptyMap()) = http.getJson(VSMOV_BASE_URL, path, params)
  return MovieSource(
    id = SourceId.VSMOV,
    search = { params -> vsmovList(get("tim-kiem", params)) },
    genres = { vsmovCategories(get("the-loai")) },
    genreMovies = { slug, params -> vsmovList(get("the-loai/$slug", params)) },
    list = { slug, params -> vsmovList(get("danh-sach/$slug", params)) },
    countries = { vsmovCategories(get("quoc-gia")) },
    countryMovies = { slug, params -> vsmovList(get("quoc-gia/$slug", params)) },
    detail = { slug -> vsmovDetail(get("phim/$slug")) },
  )
}

internal fun vsmovList(payload: JsonElement): PagedMovies {
  val root = payload.obj()
  val pagination = root?.obj("pagination")
  return PagedMovies(
    title = "",
    items = root?.array("items").orEmpty().mapNotNull { it.obj()?.let { item -> vsmovMovie(item, episodes = null) } },
    pagination = Pagination(
      totalItems = pagination?.num("totalItems")?.toInt() ?: 0,
      totalPages = pagination?.num("totalPages")?.toInt() ?: 0,
      currentPage = pagination?.num("currentPage")?.toInt() ?: 1,
      itemsPerPage = pagination?.num("totalItemsPerPage")?.toInt() ?: 0,
    ),
  )
}

internal fun vsmovCategories(payload: JsonElement): List<Category> =
  payload.obj()?.obj("data")?.array("items").orEmpty().mapNotNull { element ->
    val entry = element.obj() ?: return@mapNotNull null
    Category(id = taxonomyId(entry), name = entry.str("name").orEmpty(), slug = entry.str("slug").orEmpty())
  }

internal fun vsmovDetail(payload: JsonElement): Movie? {
  val root = payload.obj() ?: return null
  val movie = root.obj("movie") ?: return null
  return vsmovMovie(movie, episodes = vsmovEpisodes(root.array("episodes")))
}

private fun vsmovMovie(movie: JsonObject, episodes: List<EpisodeServer>?): Movie {
  val tmdb = movie.obj("tmdb")
  return movieOf(
    id = movie.str("_id").orEmpty(),
    slug = movie.str("slug").orEmpty(),
    title = movie.str("name").orEmpty(),
    originalTitle = movie.str("origin_name").orEmpty(),
    content = movie.str("content"),
    type = vsmovType(movie),
    status = toStatus(movie.str("status")),
    // Some records send `{}` instead of a url, so only real strings count.
    portrait = movie.strictStr("thumb_url"),
    landscape = movie.strictStr("poster_url"),
    quality = movie.str("quality"),
    language = movie.str("lang"),
    duration = movie.str("time"),
    year = movie.num("year")?.toInt() ?: 0,
    views = movie.num("view")?.toLong() ?: 0,
    // Arrives as a string ("7.0"); anything unparsable reads as 0 when tmdb is present.
    tmdbRating = tmdb?.let { it.num("vote_average") ?: 0.0 },
    genres = vsmovTaxa(movie.array("category")),
    countries = vsmovTaxa(movie.array("country")),
    episodeTotal = movie.str("episode_total"),
    episodeCurrent = movie.str("episode_current"),
    episodes = episodes,
  )
}

/** List payloads omit `type`; `tmdb.type` uses TMDB's own words (`tv`, `movie`). */
private fun vsmovType(movie: JsonObject): MovieType = when (movie.str("type")) {
  "series" -> MovieType.SERIES
  "single" -> MovieType.SINGLE
  else -> if (movie.obj("tmdb")?.str("type") == "tv") MovieType.SERIES else MovieType.SINGLE
}

/** `/the-loai` keys an entry as `_id`, a movie's embedded copy as `id`; the slug is the last resort. */
private fun taxonomyId(entry: JsonObject): String = entry.str("_id") ?: entry.str("id") ?: entry.str("slug").orEmpty()

private fun vsmovTaxa(entries: List<JsonElement>): List<Taxon> = entries.mapNotNull { element ->
  val entry = element.obj() ?: return@mapNotNull null
  Taxon(id = taxonomyId(entry), name = entry.str("name").orEmpty(), slug = entry.str("slug").orEmpty())
}

private fun vsmovEpisodes(servers: List<JsonElement>): List<EpisodeServer> = servers.mapNotNull { element ->
  val server = element.obj() ?: return@mapNotNull null
  EpisodeServer(
    // The CMS pads server names with newlines and spaces.
    serverName = server.str("server_name")?.replace(WHITESPACE, " ")?.trim().orEmpty(),
    episodes = server.array("server_data").mapNotNull { episodeElement ->
      val episode = episodeElement.obj() ?: return@mapNotNull null
      val name = episode.str("name").orEmpty()
      val embed = episode.str("link_embed")
      Episode(
        name = name,
        slug = episode.str("slug").orEmpty(),
        filename = episode.str("filename") ?: name,
        // VSMov publishes embed pages only; the HLS playlist behind each is derived from its url.
        streamUrl = episode.str("link_m3u8").takeUnless { it.isNullOrEmpty() } ?: toVsmovStreamUrl(embed),
        embedUrl = embed.orEmpty(),
      )
    },
  )
}
