package com.movieapp.tv.ui.detail

import com.movieapp.tv.data.source.movieOf
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.EpisodeServer
import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayActionTest {
  private fun episode(name: String, slug: String) = Episode(name, slug, "", "https://cdn.example/$slug.m3u8", "")

  private val vietsub = EpisodeServer("Vietsub #1", listOf(episode("Tập 01", "tap-01"), episode("Tập 02", "tap-02"), episode("Tập 03", "tap-03")))
  private val dubbed = EpisodeServer("Thuyết Minh #1", listOf(episode("1", "tap-01"), episode("2", "tap-02"), episode("3", "tap-03")))

  private fun movie(type: MovieType, servers: List<EpisodeServer>) = movieOf(
    id = "m1", slug = "muoi-nam", title = "Mười Năm", originalTitle = "", content = null, type = type,
    status = MovieStatus.COMPLETED, portrait = null, landscape = null, quality = null, language = null,
    duration = null, year = 2026, views = 0, tmdbRating = null, genres = emptyList(), countries = emptyList(),
    episodeTotal = null, episodeCurrent = null, episodes = servers,
  ).copy(sourceId = SourceId.KKPHIM)

  private val series = movie(MovieType.SERIES, listOf(vietsub, dubbed))
  private val film = movie(MovieType.SINGLE, listOf(EpisodeServer("Vietsub #1", listOf(episode("Full", "full")))))

  private fun record(
    episodeSlug: String,
    position: Double,
    duration: Double,
    updatedAt: Long = 1,
    serverName: String = "Vietsub #1",
    sourceId: String? = "kkphim",
    movieId: String = "m1",
  ) = WatchProgress("p1", movieId, "muoi-nam", episodeSlug, serverName, sourceId, position, duration, updatedAt)

  @Test
  fun withNoRecordPlaysTheFirstEpisodeOfTheChosenServer() {
    assertEquals(PlayAction("Xem tập 1", vietsub.episodes[0], "Vietsub #1"), playAction(series, "Vietsub #1", emptyList()))
    assertEquals(PlayAction("Xem tập 1", dubbed.episodes[0], "Thuyết Minh #1"), playAction(series, "Thuyết Minh #1", emptyList()))
    assertEquals("Xem phim", playAction(film, "Vietsub #1", emptyList())!!.label)
  }

  @Test
  fun resumesAnUnfinishedEpisodeWhereItStoppedWithTheMinutesLeft() {
    // 1500 s of 2700 s: 1200 s, 20 minutes, left.
    val action = playAction(series, "Vietsub #1", listOf(record("tap-02", 1500.0, 2700.0)))
    assertEquals(PlayAction("Tiếp tục tập 2 · còn 20 phút", vietsub.episodes[1], "Vietsub #1", startPosition = 1500.0, isResume = true), action)
  }

  @Test
  fun roundsThePartialMinuteLeftUpAndNeverShowsZero() {
    // 150 s left, 94.4 % watched.
    assertEquals("Tiếp tục tập 2 · còn 3 phút", playAction(series, "Vietsub #1", listOf(record("tap-02", 2550.0, 2700.0)))!!.label)
    // 94.9 % watched is still unfinished and has under a minute left.
    assertEquals("Tiếp tục xem · còn 1 phút", playAction(film, "Vietsub #1", listOf(record("full", 949.0, 1000.0, serverName = "Vietsub #1")))!!.label)
  }

  @Test
  fun resumesWithoutMinutesWhenTheDurationWasNeverKnown() {
    val action = playAction(series, "Vietsub #1", listOf(record("tap-03", 300.0, 0.0)))!!
    assertEquals("Tiếp tục tập 3", action.label)
    assertEquals(300.0, action.startPosition, 0.0)
  }

  @Test
  fun aFinishedEpisodeMovesOnToTheNextOne() {
    // 95 % is the completion threshold, inclusive.
    val action = playAction(series, "Vietsub #1", listOf(record("tap-01", 950.0, 1000.0)))
    assertEquals(PlayAction("Xem tập 2", vietsub.episodes[1], "Vietsub #1"), action)
  }

  @Test
  fun aFinishedLastEpisodeOrFilmStartsAgainFromTheBeginning() {
    assertEquals(
      PlayAction("Xem lại từ tập 1", vietsub.episodes[0], "Vietsub #1", fromStart = true),
      playAction(series, "Vietsub #1", listOf(record("tap-03", 1000.0, 1000.0))),
    )
    assertEquals(
      PlayAction("Xem lại", film.episodes!![0].episodes[0], "Vietsub #1", fromStart = true),
      playAction(film, "Vietsub #1", listOf(record("full", 1000.0, 1000.0))),
    )
  }

  @Test
  fun followsTheNewestRecordAndKeepsItsServer() {
    val records = listOf(
      record("tap-01", 100.0, 1000.0, updatedAt = 5),
      record("tap-02", 200.0, 1000.0, updatedAt = 9, serverName = "Thuyết Minh #1"),
    )
    val action = playAction(series, "Vietsub #1", records)!!
    assertEquals(dubbed.episodes[1], action.episode)
    assertEquals("Thuyết Minh #1", action.serverName)
  }

  @Test
  fun ignoresRecordsFromAnotherSourceOrMovieButKeepsRecordsWithoutASource() {
    assertEquals("Xem tập 1", playAction(series, "Vietsub #1", listOf(record("tap-02", 500.0, 1000.0, sourceId = "vsmov")))!!.label)
    assertEquals("Xem tập 1", playAction(series, "Vietsub #1", listOf(record("tap-02", 500.0, 1000.0, movieId = "m2")))!!.label)
    assertEquals("Tiếp tục tập 2 · còn 9 phút", playAction(series, "Vietsub #1", listOf(record("tap-02", 500.0, 1000.0, sourceId = null)))!!.label)
  }

  @Test
  fun ignoresARecordNamingAnEpisodeTheMovieDoesNotList() {
    assertEquals("Xem tập 1", playAction(series, "Vietsub #1", listOf(record("tap-full", 500.0, 1000.0)))!!.label)
  }

  @Test
  fun isNullWhenTheServerListsNoEpisode() {
    assertNull(playAction(movie(MovieType.SERIES, emptyList()), "Vietsub #1", emptyList()))
  }

  @Test
  fun labelsNumberedEpisodesAndKeepsOtherNames() {
    assertEquals("tập 3", episodeLabel("03"))
    assertEquals("tập 12", episodeLabel("Tập 12"))
    assertEquals("Full", episodeLabel("Full"))
  }
}
