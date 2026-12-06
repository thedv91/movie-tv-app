package com.movieapp.tv.data.store

import com.movieapp.tv.domain.Profile
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.WatchProgress
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Watched past this fraction of its duration, an episode no longer counts as in progress. */
const val COMPLETION_THRESHOLD = 0.95

/** Watched past [COMPLETION_THRESHOLD]. A record whose duration was never known counts as unfinished. */
fun WatchProgress.isFinished(): Boolean = durationSeconds > 0 && positionSeconds / durationSeconds >= COMPLETION_THRESHOLD

/*
 * Keys and value shapes written by the React Native build (docs/migration/mmkv-layout.md).
 * This app reads and writes the same keys in the same shapes, so it opens with the
 * viewer's data after installing over 1.0.2.
 */
private const val PROFILES_KEY = "@movie_app/profiles"
private const val ACTIVE_PROFILE_ID_KEY = "@movie_app/active_profile_id"
private const val ACTIVE_PROFILE_STATE_KEY = "@movie_app/active_profile"
private const val PREFERRED_SOURCE_KEY = "@movie_app/preferred_source"
private const val SUBTITLE_STYLE_KEY = "@movie_app/subtitle_style"
private fun progressKey(profileId: String) = "@movie_app/progress/$profileId"

private val SEED_PROFILES = listOf(
  Profile("local-profile-001", "Harry", "https://ui-avatars.com/api/?name=Harry&background=FCC01B&color=141414"),
  Profile("local-profile-002", "Mai", "https://ui-avatars.com/api/?name=Mai&background=0070F3&color=fff"),
  Profile("local-profile-003", "Kids", "https://ui-avatars.com/api/?name=Kids&background=00B06B&color=fff"),
)

/** Option ids, not values, so an option can be retuned without migrating saved settings. */
data class SubtitleStyleIds(
  val fontId: String = "default",
  val colorId: String = "white",
  val sizeId: String = "medium",
  val positionId: String = "medium",
)

class UserDataStore(private val store: KeyValueStore) {
  private val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
  }
  private val progressByProfile = HashMap<String, StoredProgress>()

  /**
   * Records this build cannot decode (a missing field, a null number) are left out of
   * the app but written back on every save. A stored value that is not a JSON array at
   * all holds no readable record and is replaced by the next save.
   */
  private class StoredProgress(val readable: MutableList<WatchProgress>, val unreadable: List<JsonElement>)

  fun profiles(): List<Profile> {
    val raw = store.getString(PROFILES_KEY)
    if (raw == null) {
      store.putString(PROFILES_KEY, json.encodeToString(ListSerializer(Profile.serializer()), SEED_PROFILES))
      return SEED_PROFILES
    }
    // An unreadable list stays in storage as it is; the seeds only stand in for it.
    return decodeEach(raw, Profile.serializer()).first.ifEmpty { SEED_PROFILES }
  }

  /**
   * The React Native build kept the active profile in two keys. Its UI read the
   * Zustand one, which the startup bootstrap filled from the plain key when empty,
   * and the plain key fell back to the first profile on first launch.
   */
  fun resolveActiveProfileId(): String {
    val plain = store.getString(ACTIVE_PROFILE_ID_KEY)
    val zustand = readZustandState(ACTIVE_PROFILE_STATE_KEY)?.get("activeProfileId")?.jsonPrimitive?.contentOrNull
    if (plain == null) {
      val first = profiles().first().id
      setActiveProfileId(first)
      return first
    }
    if (zustand == null) writeZustandState(ACTIVE_PROFILE_STATE_KEY) { put("activeProfileId", plain) }
    return zustand ?: plain
  }

  fun setActiveProfileId(profileId: String) {
    store.putString(ACTIVE_PROFILE_ID_KEY, profileId)
    writeZustandState(ACTIVE_PROFILE_STATE_KEY) { put("activeProfileId", profileId) }
  }

  fun preferredSource(): SourceId =
    SourceId.fromId(readZustandState(PREFERRED_SOURCE_KEY)?.get("preferredSourceId")?.jsonPrimitive?.contentOrNull)
      // VSMov serves soft subtitles next to its streams; KKPhim's are burned in.
      ?: SourceId.VSMOV

  fun setPreferredSource(source: SourceId) {
    writeZustandState(PREFERRED_SOURCE_KEY) { put("preferredSourceId", source.id) }
  }

  fun subtitleStyle(): SubtitleStyleIds {
    val state = readZustandState(SUBTITLE_STYLE_KEY) ?: return SubtitleStyleIds()
    val defaults = SubtitleStyleIds()
    fun read(key: String, fallback: String) = (state[key] as? JsonPrimitive)?.contentOrNull ?: fallback
    return SubtitleStyleIds(
      fontId = read("fontId", defaults.fontId),
      colorId = read("colorId", defaults.colorId),
      sizeId = read("sizeId", defaults.sizeId),
      positionId = read("positionId", defaults.positionId),
    )
  }

  fun setSubtitleStyle(style: SubtitleStyleIds) {
    writeZustandState(SUBTITLE_STYLE_KEY) {
      put("fontId", style.fontId)
      put("colorId", style.colorId)
      put("sizeId", style.sizeId)
      put("positionId", style.positionId)
    }
  }

  @Synchronized
  fun progress(profileId: String, movieId: String, episodeSlug: String): WatchProgress? =
    stored(profileId).readable.firstOrNull { it.movieId == movieId && it.episodeSlug == episodeSlug }

  /** Every record of [movieId], finished ones included. */
  @Synchronized
  fun movieProgress(profileId: String, movieId: String): List<WatchProgress> = stored(profileId).readable.filter { it.movieId == movieId }

  /** Unfinished records, newest first. A record whose duration was never known counts as unfinished. */
  @Synchronized
  fun inProgress(profileId: String): List<WatchProgress> =
    stored(profileId).readable
      .filter { !it.isFinished() }
      .sortedByDescending { it.updatedAt }

  @Synchronized
  fun saveProgress(progress: WatchProgress) {
    val stored = stored(progress.profileId)
    val records = stored.readable
    val index = records.indexOfFirst { it.movieId == progress.movieId && it.episodeSlug == progress.episodeSlug }
    if (index >= 0) records[index] = progress else records += progress
    val all = JsonArray(records.map { json.encodeToJsonElement(WatchProgress.serializer(), it) } + stored.unreadable)
    store.putString(progressKey(progress.profileId), json.encodeToString(JsonArray.serializer(), all))
  }

  private fun stored(profileId: String): StoredProgress = progressByProfile.getOrPut(profileId) {
    val raw = store.getString(progressKey(profileId))
    if (raw == null) return@getOrPut StoredProgress(mutableListOf(), emptyList())
    val (readable, unreadable) = decodeEach(raw, WatchProgress.serializer())
    StoredProgress(readable.toMutableList(), unreadable)
  }

  /** Decodes a stored JSON array item by item; an item that does not fit [serializer] is returned apart instead of failing the whole list. */
  private fun <T> decodeEach(raw: String, serializer: KSerializer<T>): Pair<List<T>, List<JsonElement>> {
    val items = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList<T>() to emptyList()
    val readable = mutableListOf<T>()
    val unreadable = mutableListOf<JsonElement>()
    for (item in items) {
      runCatching { json.decodeFromJsonElement(serializer, item) }.fold({ readable += it }, { unreadable += item })
    }
    return readable to unreadable
  }

  /** Zustand's persist middleware stores `{"state": {...}, "version": 0}`. */
  private fun readZustandState(key: String): JsonObject? =
    store.getString(key)?.let { raw -> runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()?.get("state") as? JsonObject }

  private fun writeZustandState(key: String, state: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) {
    val value = buildJsonObject {
      put("state", buildJsonObject(state))
      put("version", 0)
    }
    store.putString(key, value.toString())
  }
}
