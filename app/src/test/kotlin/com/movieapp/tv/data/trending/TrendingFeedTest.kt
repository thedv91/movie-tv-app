package com.movieapp.tv.data.trending

import com.movieapp.tv.data.source.MovieSource
import com.movieapp.tv.data.source.movieOf
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.SourceId
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class TrendingFeedTest {
  /**
   * Shape of trending.json as update.mjs writes it, trimmed: the legacy top-level fields, two
   * badge charts, a chart without badges or optional fields, one the app cannot read and a
   * repeated id.
   */
  private val feed = parseTrendingFeed(
    """
    {
      "country": "VN",
      "week": "2026-12-06",
      "source": "https://www.netflix.com/tudum/top10",
      "items": [{ "category": "tv", "rank": 7, "title": "The Body", "season": 1, "tmdb": null, "slugs": {} }],
      "lists": [
        {
          "id": "vn-tv-weekly", "title": "Top 10 phim bộ tuần này", "shortTitle": "Phim bộ",
          "description": "Top 10 Netflix tại Việt Nam, cập nhật mỗi tuần", "badges": true, "period": "2026-12-06",
          "items": [
            { "category": "tv", "rank": 7, "title": "The Body", "season": 1,
              "tmdb": { "type": "tv", "id": "291507" }, "slugs": { "kkphim": "the-body", "vsmov": "the-xac" } }
          ]
        },
        {
          "id": "vn-films-weekly", "title": "Top 10 phim lẻ tuần này", "shortTitle": "Phim lẻ", "badges": true,
          "items": [
            { "category": "films", "rank": 8, "title": "Mai", "season": null, "tmdb": null, "slugs": {} },
            { "category": "films", "rank": 1, "title": "Red Notice", "season": null,
              "tmdb": { "type": "movie", "id": "512195" }, "slugs": { "vsmov": "lenh-truy-na-do" } }
          ]
        },
        {
          "id": "all-time", "title": "Hay nhất mọi thời đại", "period": null,
          "items": [
            { "category": "films", "rank": 4, "title": "Red Notice", "season": null,
              "tmdb": { "type": "movie", "id": "512195" }, "slugs": { "vsmov": "lenh-truy-na-do", "nguonc": "red-notice" } }
          ]
        },
        { "id": "broken", "title": "Rank is not a number", "items": [{ "rank": "first", "slugs": {} }] },
        { "id": "vn-tv-weekly", "title": "Repeated id", "items": [] }
      ]
    }
    """.trimIndent()
  )

  private val theBody = feed.lists[0].items[0]
  private val mai = feed.lists[1].items[0]

  /** Every detail request the fake sources receive, as source to slug. */
  private val asked = mutableListOf<Pair<SourceId, String>>()

  private fun source(id: SourceId, answer: (slug: String) -> Movie?) = MovieSource(id, detail = { slug ->
    asked += id to slug
    answer(slug)
  })

  private fun movie(slug: String) = movieOf(
    id = slug, slug = slug, title = slug, originalTitle = "", content = null, type = MovieType.SERIES,
    status = MovieStatus.COMPLETED, portrait = null, landscape = null, quality = null, language = null,
    duration = null, year = 2026, views = 0, tmdbRating = null, genres = emptyList(), countries = emptyList(),
    episodeTotal = null, episodeCurrent = null, episodes = null,
  )

  @Test
  fun readsTheChartsInFeedOrderAndDropsOnesTheAppCannotUse() {
    assertEquals(listOf("vn-tv-weekly", "vn-films-weekly", "all-time"), feed.lists.map { it.id })
    val (tv, _, allTime) = feed.lists
    assertEquals("Top 10 phim bộ tuần này", tv.title)
    assertEquals("Phim bộ", tv.tabTitle)
    assertEquals("Top 10 Netflix tại Việt Nam, cập nhật mỗi tuần", tv.description)
    assertTrue(tv.badges)
    assertEquals(7, theBody.rank)
    assertEquals(mapOf("kkphim" to "the-body", "vsmov" to "the-xac"), theBody.slugs)
    assertEquals(emptyMap<String, String>(), mai.slugs)
    assertEquals("Hay nhất mọi thời đại", allTime.tabTitle)
    assertEquals("", allTime.description)
    assertFalse(allTime.badges)
  }

  @Test
  fun rejectsAFeedWithoutLists() {
    assertThrows(IllegalArgumentException::class.java) { parseTrendingFeed("""{ "week": "2026-12-06", "items": [] }""") }
  }

  @Test
  fun opensTheTitleOnTheFirstSourceInTheChainWithThatSourcesSlug() = runTest {
    val chain = listOf(source(SourceId.VSMOV, ::movie), source(SourceId.KKPHIM, ::movie))
    val opened = theBody.resolveOn(chain)!!
    assertEquals("the-xac", opened.slug)
    assertEquals(SourceId.VSMOV, opened.sourceId)
    assertEquals(listOf(SourceId.VSMOV to "the-xac"), asked)
  }

  @Test
  fun skipsASourceThatDoesNotCarryTheTitleWithoutAskingIt() = runTest {
    val chain = listOf(source(SourceId.NGUONC, ::movie), source(SourceId.KKPHIM, ::movie))
    assertEquals(SourceId.KKPHIM, theBody.resolveOn(chain)!!.sourceId)
    assertEquals(listOf(SourceId.KKPHIM to "the-body"), asked)
  }

  @Test
  fun aFailingOrEmptySourceHandsOverToTheNextWithItsOwnSlug() = runTest {
    val failing = theBody.resolveOn(listOf(source(SourceId.KKPHIM) { throw IOException("down") }, source(SourceId.VSMOV, ::movie)))
    assertEquals(SourceId.VSMOV, failing!!.sourceId)
    val unknown = theBody.resolveOn(listOf(source(SourceId.KKPHIM) { null }, source(SourceId.VSMOV, ::movie)))
    assertEquals(SourceId.VSMOV, unknown!!.sourceId)
    assertEquals(listOf(SourceId.KKPHIM to "the-body", SourceId.VSMOV to "the-xac", SourceId.KKPHIM to "the-body", SourceId.VSMOV to "the-xac"), asked)
  }

  @Test
  fun mapsEverySourcesSlugToItsPlaceInTheBadgeChartsOnly() {
    assertEquals(
      mapOf(
        "the-body" to ChartPosition(7, "Phim bộ"),
        "the-xac" to ChartPosition(7, "Phim bộ"),
        "lenh-truy-na-do" to ChartPosition(1, "Phim lẻ"),
      ),
      feed.positionsBySlug(),
    )
  }

  @Test
  fun aTitleInTwoBadgeChartsKeepsItsPlaceInTheFirst() {
    val repeated = feed.copy(lists = feed.lists.take(2) + feed.lists[2].copy(id = "later", badges = true))
    assertEquals(ChartPosition(1, "Phim lẻ"), repeated.positionsBySlug()["lenh-truy-na-do"])
    assertEquals(ChartPosition(4, "Hay nhất mọi thời đại"), repeated.positionsBySlug()["red-notice"])
  }

  @Test
  fun isNullWhenNoSourceCanServeTheTitle() = runTest {
    assertNull(mai.resolveOn(listOf(source(SourceId.KKPHIM, ::movie))))
    assertNull(theBody.resolveOn(listOf(source(SourceId.KKPHIM) { throw IOException("down") }, source(SourceId.NGUONC, ::movie))))
  }
}
