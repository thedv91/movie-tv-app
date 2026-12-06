package com.movieapp.tv.data.source

import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.EpisodeServer
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.PagedMovies
import com.movieapp.tv.domain.Pagination
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.Taxon
import java.text.Normalizer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private const val NGUONC_BASE_URL = "https://phim.nguonc.com/api"

private const val GROUP_GENRE = "Thể loại"
private const val GROUP_COUNTRY = "Quốc gia"
private const val GROUP_YEAR = "Năm"

private val COMPLETED_EPISODE = Regex("hoàn tất|full", RegexOption.IGNORE_CASE)

/** The combining marks NFD splits off a precomposed Vietnamese letter. */
private val COMBINING_MARKS = Regex("[\\u0300-\\u036f]")

private val NON_SLUG_CHARS = Regex("[^a-z0-9]+")

/**
 * NguonC has its own schema, no taxonomy-list or home endpoint, and absolute image
 * urls. It publishes embed pages only, so its titles browse but never play.
 */
fun nguoncSource(http: HttpJson): MovieSource {
  suspend fun get(path: String, params: QueryParams = emptyMap()) = http.getJson(NGUONC_BASE_URL, path, params)
  return MovieSource(
    id = SourceId.NGUONC,
    search = { params -> nguoncList(get("films/search", params)) },
    genreMovies = { slug, params -> nguoncList(get("films/the-loai/$slug", params)) },
    list = { slug, params -> nguoncList(get("films/danh-sach/$slug", params)) },
    countryMovies = { slug, params -> nguoncList(get("films/quoc-gia/$slug", params)) },
    detail = { slug -> get("film/$slug").obj()?.obj("movie")?.let { nguoncMovie(it, withEpisodes = true) } },
  )
}

internal fun nguoncList(payload: JsonElement): PagedMovies {
  val root = payload.obj()
  val paginate = root?.obj("paginate")
  val cat = root?.obj("cat")
  return PagedMovies(
    title = cat?.str("name") ?: cat?.str("title").orEmpty(),
    items = root?.array("items").orEmpty().mapNotNull { it.obj()?.let { film -> nguoncMovie(film, withEpisodes = false) } },
    pagination = Pagination(
      totalItems = paginate?.num("total_items")?.toInt() ?: 0,
      totalPages = paginate?.num("total_page")?.toInt() ?: 0,
      currentPage = paginate?.num("current_page")?.toInt() ?: 1,
      itemsPerPage = paginate?.num("items_per_page")?.toInt() ?: 0,
    ),
  )
}

internal fun nguoncMovie(film: JsonObject, withEpisodes: Boolean): Movie {
  val total = film.num("total_episodes")?.toLong() ?: 0
  val groups = film.obj("category")
  val slug = film.str("slug").orEmpty()
  // List payloads send the year as a string; detail payloads only as a "Năm" group entry.
  val yearText = film.str("year") ?: groupList(groups, GROUP_YEAR).firstOrNull()?.str("name")
  return movieOf(
    // List payloads omit the id; the slug is the only stable key.
    id = film.str("id") ?: slug,
    slug = slug,
    title = film.str("name").orEmpty(),
    originalTitle = film.str("original_name").orEmpty(),
    content = film.str("description"),
    // Episode count is the only single/series signal list payloads carry.
    type = if (total > 1) MovieType.SERIES else MovieType.SINGLE,
    // Never TRAILER: NguonC carries no trailer url, and the detail screen swaps in a
    // trailer-only layout on that status.
    status = if (COMPLETED_EPISODE.containsMatchIn(film.str("current_episode").orEmpty())) MovieStatus.COMPLETED else MovieStatus.UPDATING,
    portrait = film.str("thumb_url"),
    landscape = film.str("poster_url"),
    quality = film.str("quality"),
    language = film.str("language"),
    duration = film.str("time"),
    year = yearText?.trim()?.toDoubleOrNull()?.toInt() ?: 0,
    views = 0,
    tmdbRating = null,
    genres = taxa(groups, GROUP_GENRE),
    countries = taxa(groups, GROUP_COUNTRY),
    episodeTotal = if (total != 0L) total.toString() else null,
    episodeCurrent = film.str("current_episode"),
    episodes = if (withEpisodes) nguoncEpisodes(film.array("episodes")) else null,
  )
}

/** Groups are keyed by a 1-based index; their identity lives in `group.name`. */
private fun groupList(groups: JsonObject?, groupName: String): List<JsonObject> =
  groups?.values.orEmpty()
    .mapNotNull { it.obj() }
    .firstOrNull { it.obj("group")?.str("name") == groupName }
    ?.array("list").orEmpty()
    .mapNotNull { it.obj() }

/** NguonC's `films/the-loai/{slug}` routes accept the ASCII-folded name, so the slug is derived from it. */
private fun taxa(groups: JsonObject?, groupName: String): List<Taxon> = groupList(groups, groupName).map { entry ->
  val name = entry.str("name").orEmpty()
  Taxon(id = entry.str("id").orEmpty(), name = name, slug = slugify(name))
}

internal fun slugify(value: String): String =
  Normalizer.normalize(value, Normalizer.Form.NFD)
    .replace(COMBINING_MARKS, "")
    .replace("đ", "d")
    .replace("Đ", "D")
    .lowercase()
    .replace(NON_SLUG_CHARS, "-")
    .trim('-')

private fun nguoncEpisodes(servers: List<JsonElement>): List<EpisodeServer> = servers.mapNotNull { element ->
  val server = element.obj() ?: return@mapNotNull null
  EpisodeServer(
    serverName = server.str("server_name").orEmpty(),
    episodes = server.array("items").mapNotNull { itemElement ->
      val item = itemElement.obj() ?: return@mapNotNull null
      val name = item.str("name").orEmpty()
      // No direct stream: the HLS-only player has nothing to attach to.
      Episode(name = name, slug = item.str("slug").orEmpty(), filename = name, streamUrl = "", embedUrl = item.str("embed").orEmpty())
    },
  )
}
