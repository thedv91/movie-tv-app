package com.movieapp.tv.data.subtitle

import com.movieapp.tv.domain.SubtitleCue

/*
 * `[hh:]mm:ss(.|,)mmm`. VSMov names every subtitle `.vtt`, but some files are SubRip
 * underneath (WEBVTT header, comma before the milliseconds), which a strict WebVTT
 * parser, ExoPlayer's included, drops cue by cue. That is why the app parses cues itself.
 */
private const val TIMESTAMP = "(?:(\\d+):)?(\\d{1,2}):(\\d{1,2})[.,](\\d{1,3})"
private val TIMING_LINE = Regex("^\\s*$TIMESTAMP\\s*-->\\s*$TIMESTAMP")
private val BLOCK_SEPARATOR = Regex("\\r?\\n\\s*\\r?\\n")
private val LINE_SEPARATOR = Regex("\\r?\\n")

/** Styling tags (`<i>`, `<c.yellow>`, `<v Speaker>`) and ASS overrides (`{\\an8}`) mean nothing in plain text. */
private val TAG = Regex("<[^>]*>")
// The closing brace is escaped: Android's ICU regex rejects a bare "}" that the JVM accepts.
private val ASS_OVERRIDE = Regex("\\{\\\\[^}]*\\}")

/** Parses WebVTT or SubRip text into cues sorted by start time. */
fun parseSubtitleCues(raw: String): List<SubtitleCue> {
  val cues = mutableListOf<SubtitleCue>()
  for (block in raw.removePrefix("\uFEFF").split(BLOCK_SEPARATOR)) {
    val lines = block.split(LINE_SEPARATOR)
    val timingIndex = lines.indexOfFirst { TIMING_LINE.containsMatchIn(it) }
    if (timingIndex == -1) continue

    val timing = TIMING_LINE.find(lines[timingIndex])!!.groupValues
    val text = lines.drop(timingIndex + 1)
      .map { it.replace(TAG, "").replace(ASS_OVERRIDE, "").trim() }
      .filter { it.isNotEmpty() }
      .joinToString("\n")
    if (text.isEmpty()) continue

    cues += SubtitleCue(
      startSeconds = toSeconds(timing[1], timing[2], timing[3], timing[4]),
      endSeconds = toSeconds(timing[5], timing[6], timing[7], timing[8]),
      text = text,
    )
  }
  return cues.sortedBy { it.startSeconds }
}

/** Text of every cue on screen at [seconds], one cue per line; the end time is exclusive. */
fun cueTextAt(cues: List<SubtitleCue>, seconds: Double): String =
  cues.filter { it.startSeconds <= seconds && seconds < it.endSeconds }.joinToString("\n") { it.text }

private fun toSeconds(hours: String, minutes: String, seconds: String, fraction: String): Double =
  (hours.toIntOrNull() ?: 0) * 3600 + minutes.toInt() * 60 + seconds.toInt() + fraction.padEnd(3, '0').toInt() / 1000.0
