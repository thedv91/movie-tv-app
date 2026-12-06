package com.movieapp.tv.data.source

import com.movieapp.tv.domain.SourceId
import java.net.URI
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * The Referer an embed host demands before it serves the page, or null when it needs none.
 * NguonC's embed host (`embed*.streamc.xyz`) answers 403 from Cloudflare to any request
 * that does not come from the catalogue site.
 */
fun embedReferer(source: SourceId?): String? = when (source) {
  SourceId.NGUONC -> "https://phim.nguonc.com/"
  else -> null
}

/**
 * Whether an embed url from a source's API may be opened in the JavaScript-enabled WebView: https
 * with a host. Anything else (`file:`, `javascript:`, plain http) is treated as no embed at all.
 */
fun isPlayableEmbedUrl(url: String): Boolean =
  runCatching { URI(url).let { it.scheme.equals("https", ignoreCase = true) && !it.host.isNullOrEmpty() } }.getOrDefault(false)

/**
 * What the embed page's player reports about the film; [durationSeconds] is 0 until the media
 * has loaded, and [inAd] is true while the page plays its own pre-roll.
 */
data class EmbedVideoState(val positionSeconds: Double, val durationSeconds: Double, val paused: Boolean, val inAd: Boolean)

/**
 * Reads the `[position, duration, paused, inAd]` array the player screen's script returns.
 * "null" (no `<video>` yet, as while the page runs its bot check) and anything malformed
 * read as null. `duration` is NaN before the media loads, which JSON sends as null.
 */
fun parseEmbedVideoState(result: String?): EmbedVideoState? {
  val values = runCatching { Json.parseToJsonElement(result.orEmpty()) as? JsonArray }.getOrNull() ?: return null
  if (values.size != 4) return null
  val position = (values[0] as? JsonPrimitive)?.doubleOrNull ?: return null
  val duration = (values[1] as? JsonPrimitive)?.doubleOrNull ?: 0.0
  val paused = (values[2] as? JsonPrimitive)?.booleanOrNull ?: return null
  val inAd = (values[3] as? JsonPrimitive)?.booleanOrNull ?: return null
  return EmbedVideoState(position, duration, paused, inAd)
}
