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
import org.junit.Assert.assertNull
import org.junit.Test

class TrendingFeedTest {
  /** Shape of trending.json as update.sh writes it, trimmed to two entries. */
  private val feed = parseTrendingFeed(
    """
    {
      "country": "VN",
      "week": "2026-11-29",
      "source": "https://www.netflix.com/tudum/top10",
      "items": [
        {
          "category": "films", "rank": 8, "title": "Mai", "season": null, "tmdb": null, "slugs": {}
        },
        {
          "category": "tv", "rank": 7, "title": "The Body", "season": 1,
          "tmdb": { "type": "tv", "id": "291507" },
          "slugs": { "kkphim": "the-body", "vsmov": "the-xac" }
        }
      ]
    }
    """.trimIndent()
  )

  private val theBody = feed.items[1]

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
  fun readsTheFieldsTheAppUsesAndIgnoresTheRest() {
    val (film, show) = feed.items
    assertEquals(TrendingCategory.FILMS, film.category)
    assertEquals(8, film.rank)
    assertEquals(emptyMap<String, String>(), film.slugs)
    assertEquals(TrendingCategory.TV, show.category)
    assertEquals(7, show.rank)
    assertEquals(mapOf("kkphim" to "the-body", "vsmov" to "the-xac"), show.slugs)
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
  fun mapsEverySourcesSlugToTheTitlesPlaceAndSkipsTitlesNoSourceCarries() {
    assertEquals(
      mapOf("the-body" to ChartPosition(TrendingCategory.TV, 7), "the-xac" to ChartPosition(TrendingCategory.TV, 7)),
      feed.positionsBySlug(),
    )
  }

  @Test
  fun isNullWhenNoSourceCanServeTheTitle() = runTest {
    assertNull(feed.items[0].resolveOn(listOf(source(SourceId.KKPHIM, ::movie))))
    assertNull(theBody.resolveOn(listOf(source(SourceId.KKPHIM) { throw IOException("down") }, source(SourceId.NGUONC, ::movie))))
  }
}
