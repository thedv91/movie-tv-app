package com.movieapp.tv.data.source

import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.Taxon
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expectations read by hand from the responses recorded in fixtures/source-responses. */
class AdapterContractTest {
  private fun fixture(path: String): JsonElement = Json.parseToJsonElement(File("../fixtures/source-responses/$path").readText())

  @Test
  fun kkphimSwapsItsImagesAndLetsTheOnlyImageStandInForTheOther() {
    val home = kkphimList(fixture("kkphim/home.json")).items.first()
    assertEquals("my-crazy-feminist-girlfriend", home.slug)
    assertEquals("https://phimimg.com/uploads/movies/20261205/my-crazy-feminist-girlfriend-poster-2.webp", home.thumbUrl)
    assertEquals(home.thumbUrl, home.posterUrl)

    val listed = kkphimList(fixture("kkphim/list.json"))
    val first = listed.items.first()
    assertEquals("https://phimimg.com/uploads/movies/20261205/my-crazy-feminist-girlfriend-poster-2.webp", first.thumbUrl)
    assertEquals("https://phimimg.com/uploads/movies/20261205/my-crazy-feminist-girlfriend-thumb-2.webp", first.posterUrl)
    assertEquals(4.5, first.tmdbRating)
    assertEquals(MovieStatus.UPDATING, first.status)
    assertEquals("Phim Lẻ", listed.title)
    assertNull(first.episodes)
  }

  @Test
  fun kkphimReadsPageRangesAsTotalPagesLikeTheReactNativeBuild() {
    assertEquals(5, kkphimList(fixture("kkphim/home.json")).pagination.totalPages)
    assertEquals(0, kkphimList(fixture("kkphim/list.json")).pagination.totalPages)
  }

  @Test
  fun kkphimDetailCarriesEpisodesAndNormalisesStatusAndContent() {
    val payload = fixture("kkphim/detail-series.json").obj()!!.obj("data")!!.obj("item")!!
    val movie = kkphimMovie(payload)
    assertEquals(MovieType.SERIES, movie.type)
    assertEquals(MovieStatus.UPDATING, movie.status)
    assertEquals("10", movie.episodeTotal)
    assertEquals("Tập 08", movie.episodeCurrent)
    assertTrue(movie.synopsis.startsWith("Hoàng hậu Navier"))
    assertEquals("https://phimimg.com/uploads/movies/20261105/hoang-hau-tai-hon-poster.webp", movie.thumbUrl)
    val server = movie.episodes!!.single()
    assertEquals("Vietsub", server.serverName)
    assertEquals(8, server.episodes.size)
    assertEquals("tap-01", server.episodes.first().slug)
    assertEquals("https://a.kvp1202.com/20261105/fNb6KqKV/index.m3u8", server.episodes.first().streamUrl)
  }

  @Test
  fun kkphimCategoriesReadUnderscoreIds() {
    val genres = kkphimCategories(fixture("kkphim/genres.json"))
    assertEquals("2fb53017b3be83cd754a08adab3e916c", genres.first().id)
    assertEquals("bi-an", genres.first().slug)
  }

  @Test
  fun vsmovDetailDerivesTheStreamAndCoercesLooseTypes() {
    val movie = vsmovDetail(fixture("vsmov/detail-movie.json"))!!
    assertEquals("55391", movie.id)
    assertEquals("https://vsmov.com/storage/images/fsZFJjUQZL4iePORuH6WECZAitg.jpg", movie.thumbUrl)
    assertEquals("https://vsmov.com/storage/images/eje6RaOBEPlPuiuX4TDwug8XXDd.jpg", movie.posterUrl)
    assertEquals(7.0, movie.tmdbRating)
    assertEquals(MovieStatus.COMPLETED, movie.status)
    assertEquals(listOf(Taxon("58", "Chiến Tranh", "chien-tranh")), movie.genres)
    val server = movie.episodes!!.single()
    assertEquals("Vietsub #1", server.serverName)
    assertEquals("https://v10.streamvsmov.com/stream/7cd613f1-c408-4a3c-a108-b20684b7cdb7/master.m3u8", server.episodes.single().streamUrl)
    assertEquals("https://v10.streamvsmov.com/video/7cd613f1-c408-4a3c-a108-b20684b7cdb7", server.episodes.single().embedUrl)
  }

  @Test
  fun vsmovListInfersTypeFromTmdbAndReadsItsPagination() {
    val page = vsmovList(fixture("vsmov/list.json"))
    val first = page.items.first()
    assertEquals(MovieType.SINGLE, first.type)
    assertEquals(2010, first.releaseYear)
    assertEquals(7.0, first.tmdbRating)
    assertEquals(1946, page.pagination.totalPages)
    assertEquals(20, page.pagination.itemsPerPage)
  }

  @Test
  fun vsmovCategoriesStringifyNumericIds() {
    val genres = vsmovCategories(fixture("vsmov/genres.json"))
    assertEquals("85", genres.first().id)
    assertEquals("action-adventure", genres.first().slug)
  }

  @Test
  fun nguoncDetailHasNoStreamAndDerivesTaxonomySlugs() {
    val movie = nguoncMovie(fixture("nguonc/detail-movie.json").obj()!!.obj("movie")!!, withEpisodes = true)
    assertEquals("603effb477d4cf3d69dfce539d71d13a", movie.id)
    assertEquals(MovieType.SINGLE, movie.type)
    assertEquals(MovieStatus.COMPLETED, movie.status)
    assertEquals(2006, movie.releaseYear)
    assertEquals("1", movie.episodeTotal)
    assertEquals(listOf("chinh-kich", "lang-man", "tinh-cam"), movie.genres.map { it.slug })
    assertEquals(listOf(Taxon("d2ddea18f00665ce8623e36bd4e3c7c5", "Nhật Bản", "nhat-ban")), movie.countries)
    val episode = movie.episodes!!.single().episodes.single()
    assertEquals("", episode.streamUrl)
    assertEquals("https://embed10.streamc.xyz/embed.php?hash=56d306ce8c8462a272411fd200a6071b", episode.embedUrl)
  }

  @Test
  fun nguoncListFallsBackToTheSlugForIdsAndReadsStringYears() {
    val page = nguoncList(fixture("nguonc/list.json"))
    val first = page.items.first()
    assertEquals("la-yeu", first.id)
    assertEquals(2006, first.releaseYear)
    assertEquals("Phim lẻ", page.title)
    assertEquals(1875, page.pagination.totalPages)
  }

  @Test
  fun slugifyFoldsVietnameseLikeTheReactNativeBuild() {
    assertEquals("dam-my-dong-tinh", slugify("Đam Mỹ / Đồng Tính"))
    assertEquals("hai-huoc", slugify("  Hài Hước  "))
  }
}
