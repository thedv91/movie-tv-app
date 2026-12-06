package com.movieapp.tv

import com.movieapp.tv.domain.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class FractionWatchedTest {
  private fun record(profile: String, movie: String, episode: String, position: Double, duration: Double, at: Long) =
    WatchProgress(profile, movie, "slug-$movie", episode, "Server", null, position, duration, at)

  private fun mapOf(vararg records: WatchProgress) = records.associateBy { "${it.profileId}:${it.movieId}:${it.episodeSlug}" }

  @Test
  fun theMostRecentEpisodeDecidesTheBar() {
    val progress = mapOf(
      record("p1", "m1", "tap-1", position = 900.0, duration = 1000.0, at = 100),
      record("p1", "m1", "tap-2", position = 250.0, duration = 1000.0, at = 200),
    )
    assertEquals(mapOf("m1" to 0.25f), progress.fractionWatchedByMovie("p1"))
  }

  @Test
  fun anUnknownDurationOnTheLatestRecordShowsNoBarEvenWhenAnOlderOneHasOne() {
    val progress = mapOf(
      record("p1", "m1", "tap-1", position = 500.0, duration = 1000.0, at = 100),
      record("p1", "m1", "tap-2", position = 30.0, duration = 0.0, at = 200),
    )
    assertEquals(emptyMap<String, Float>(), progress.fractionWatchedByMovie("p1"))
  }

  @Test
  fun otherProfilesAreIgnoredAndTheFractionIsCappedAtOne() {
    val progress = mapOf(
      record("p2", "m1", "tap-1", position = 100.0, duration = 1000.0, at = 300),
      record("p1", "m1", "tap-1", position = 1200.0, duration = 1000.0, at = 100),
      record("p1", "m2", "full", position = 0.0, duration = 1000.0, at = 100),
    )
    assertEquals(mapOf("m1" to 1f, "m2" to 0f), progress.fractionWatchedByMovie("p1"))
  }
}
