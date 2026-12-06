package com.movieapp.tv.data.source

import com.movieapp.tv.domain.SubtitleTrack
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

/*
 * VSMov's API only hands out embed pages (`https://vN.streamvsmov.com/video/{hash}`).
 * The page's own player loads `/stream/{hash}/master.m3u8` from the same host, a plain
 * HLS playlist ExoPlayer can attach to directly.
 */
private val EMBED_URL = Regex("^(https://[a-z0-9-]+\\.streamvsmov\\.com)/video/([a-f0-9-]+)/?$", RegexOption.IGNORE_CASE)

/** The embed page inlines its player config; `subtitles` is the only place the file names are published. */
private val SUBTITLES_IN_EMBED = Regex("subtitles:\\s*(\\[.*?])\\s*,\\s*\n")

private val SUBTITLE_LABELS = mapOf("vie" to "Tiếng Việt", "eng" to "English")

fun isVsmovEmbed(embedUrl: String): Boolean = EMBED_URL.matches(embedUrl)

fun toVsmovStreamUrl(embedUrl: String?): String {
  val match = EMBED_URL.matchEntire(embedUrl.orEmpty()) ?: return ""
  val (origin, hash) = match.destructured
  return "$origin/stream/$hash/master.m3u8"
}

/**
 * The subtitle tracks VSMov serves next to a stream. An embed page of unexpected shape
 * yields no tracks rather than an error: the video still plays without them.
 */
suspend fun fetchVsmovSubtitles(http: HttpJson, embedUrl: String): List<SubtitleTrack> {
  if (!isVsmovEmbed(embedUrl)) return emptyList()
  return subtitlesInEmbedPage(embedUrl, http.getText(embedUrl))
}

internal fun subtitlesInEmbedPage(embedUrl: String, html: String): List<SubtitleTrack> {
  val origin = EMBED_URL.matchEntire(embedUrl)?.groupValues?.get(1) ?: return emptyList()
  val listed = SUBTITLES_IN_EMBED.find(html)?.groupValues?.get(1) ?: return emptyList()
  val entries = runCatching { Json.parseToJsonElement(listed) as? JsonArray }.getOrNull() ?: return emptyList()
  return entries.mapNotNull { element ->
    val entry = element.obj() ?: return@mapNotNull null
    val url = entry.str("url")?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
    val code = entry.str("code") ?: "und"
    SubtitleTrack(
      label = SUBTITLE_LABELS[code] ?: code.uppercase(),
      language = code,
      // Listed as a path on the embed host.
      url = if (url.startsWith("http")) url else origin + url,
    )
  }
}
