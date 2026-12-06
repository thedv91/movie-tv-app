package com.movieapp.tv.data.store

import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Seeds the exact strings the React Native build wrote (docs/migration/mmkv-layout.md). */
class UserDataStoreTest {
  private val kv = InMemoryStore()
  private val store = UserDataStore(kv)

  private val oldRecords = """[
    {"profileId":"local-profile-002","movieId":"m1","movieSlug":"thu-co-mai","episodeSlug":"tap-full","serverName":"Vietsub #1","sourceId":"vsmov","positionSeconds":120.5,"durationSeconds":6000,"updatedAt":1764900000000},
    {"profileId":"local-profile-002","movieId":"m2","movieSlug":"old-title","episodeSlug":"full","serverName":"Vietsub","positionSeconds":30,"durationSeconds":0,"updatedAt":1764900500000},
    {"profileId":"local-profile-002","movieId":"m3","movieSlug":"finished","episodeSlug":"full","serverName":"Vietsub","positionSeconds":95,"durationSeconds":100,"updatedAt":1764900900000}
  ]"""

  @Test
  fun readsProgressWrittenByTheOldBuildIncludingRecordsWithoutASource() {
    kv.putString("@movie_app/progress/local-profile-002", oldRecords)
    val inProgress = store.inProgress("local-profile-002")
    assertEquals(listOf("m2", "m1"), inProgress.map { it.movieId })
    assertNull(inProgress.first().sourceId)
    assertEquals(120.5, store.progress("local-profile-002", "m1", "tap-full")!!.positionSeconds, 0.0)
  }

  @Test
  fun completionThresholdIsExclusive() {
    fun record(id: String, position: Double) = WatchProgress("p", id, id, "e", "s", null, position, 100.0, 1)
    store.saveProgress(record("below", 94.9))
    store.saveProgress(record("at", 95.0))
    store.saveProgress(record("above", 95.1))
    assertEquals(listOf("below"), store.inProgress("p").map { it.movieId })
  }

  @Test
  fun savingReplacesTheSameEpisodeAndKeepsTheJsonShape() {
    store.saveProgress(WatchProgress("p", "m", "slug", "tap-1", "Vietsub", null, 10.0, 0.0, 1))
    store.saveProgress(WatchProgress("p", "m", "slug", "tap-1", "Vietsub", "kkphim", 20.0, 100.0, 2))
    assertEquals(
      """[{"profileId":"p","movieId":"m","movieSlug":"slug","episodeSlug":"tap-1","serverName":"Vietsub","sourceId":"kkphim","positionSeconds":20.0,"durationSeconds":100.0,"updatedAt":2}]""",
      kv.getString("@movie_app/progress/p"),
    )
  }

  @Test
  fun firstLaunchSeedsProfilesAndPicksTheFirst() {
    assertEquals("local-profile-001", store.resolveActiveProfileId())
    assertEquals("local-profile-001", kv.getString("@movie_app/active_profile_id"))
    assertEquals("""{"state":{"activeProfileId":"local-profile-001"},"version":0}""", kv.getString("@movie_app/active_profile"))
    assertEquals(listOf("Harry", "Mai", "Kids"), store.profiles().map { it.name })
  }

  @Test
  fun theZustandKeyWinsWhenTheTwoActiveProfileKeysDisagree() {
    kv.putString("@movie_app/active_profile_id", "local-profile-001")
    kv.putString("@movie_app/active_profile", """{"state":{"activeProfileId":"local-profile-003"},"version":0}""")
    assertEquals("local-profile-003", store.resolveActiveProfileId())
  }

  @Test
  fun thePlainKeyFillsAnEmptyZustandKey() {
    kv.putString("@movie_app/active_profile_id", "local-profile-002")
    assertEquals("local-profile-002", store.resolveActiveProfileId())
    assertEquals("""{"state":{"activeProfileId":"local-profile-002"},"version":0}""", kv.getString("@movie_app/active_profile"))
  }

  @Test
  fun preferredSourceDefaultsToVsmovAndReadsTheZustandShape() {
    assertEquals(SourceId.VSMOV, store.preferredSource())
    kv.putString("@movie_app/preferred_source", """{"state":{"preferredSourceId":"kkphim"},"version":0}""")
    assertEquals(SourceId.KKPHIM, store.preferredSource())
    store.setPreferredSource(SourceId.NGUONC)
    assertEquals("""{"state":{"preferredSourceId":"nguonc"},"version":0}""", kv.getString("@movie_app/preferred_source"))
  }

  @Test
  fun aStoredNguoncPreferenceReadsAsNguonc() {
    kv.putString("@movie_app/preferred_source", """{"state":{"preferredSourceId":"nguonc"},"version":0}""")
    assertEquals(SourceId.NGUONC, store.preferredSource())
  }

  @Test
  fun aStoredPreferenceForAnUnknownSourceFallsBackToVsmov() {
    kv.putString("@movie_app/preferred_source", """{"state":{"preferredSourceId":"ophim"},"version":0}""")
    assertEquals(SourceId.VSMOV, store.preferredSource())
  }

  @Test
  fun aRecordThisBuildCannotReadIsSkippedAndWrittenBackOnSave() {
    val bad = """{"profileId":"p","movieId":"bad","movieSlug":"b","episodeSlug":"full","positionSeconds":null,"durationSeconds":100,"updatedAt":1}"""
    kv.putString(
      "@movie_app/progress/p",
      """[{"profileId":"p","movieId":"good","movieSlug":"g","episodeSlug":"full","serverName":"Vietsub","positionSeconds":10,"durationSeconds":100,"updatedAt":2},$bad]""",
    )
    assertEquals(listOf("good"), store.inProgress("p").map { it.movieId })

    store.saveProgress(WatchProgress("p", "new", "n", "full", "Vietsub", null, 5.0, 100.0, 3))
    val saved = kv.getString("@movie_app/progress/p")!!
    assertEquals(listOf("good", "new"), UserDataStore(kv).inProgress("p").map { it.movieId }.sorted())
    assertEquals(true, saved.endsWith("$bad]"))
  }

  @Test
  fun unreadableProfilesFallBackToTheSeedsAndStayInStorage() {
    kv.putString("@movie_app/profiles", """[{"id":"x"}]""")
    assertEquals(listOf("Harry", "Mai", "Kids"), store.profiles().map { it.name })
    assertEquals("""[{"id":"x"}]""", kv.getString("@movie_app/profiles"))
  }

  @Test
  fun subtitleStyleKeepsStoredIdsAndDefaultsMissingOnes() {
    kv.putString("@movie_app/subtitle_style", """{"state":{"fontId":"lexend","colorId":"no-such-colour"},"version":0}""")
    assertEquals(SubtitleStyleIds(fontId = "lexend", colorId = "no-such-colour", sizeId = "medium", positionId = "medium"), store.subtitleStyle())
  }
}
