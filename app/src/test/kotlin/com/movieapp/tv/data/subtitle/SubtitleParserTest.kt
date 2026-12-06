package com.movieapp.tv.data.subtitle

import com.movieapp.tv.domain.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleParserTest {
  @Test
  fun parsesStandardWebVttWithShortTimestamps() {
    val cues = parseSubtitleCues("WEBVTT\n\n00:15.598 --> 00:17.517\nSắp đến lúc rồi.\n\n00:20.270 --> 00:22.897\n- Nhiều cách ra đi.\n- Amen.\n")
    assertEquals(
      listOf(
        SubtitleCue(15.598, 17.517, "Sắp đến lúc rồi."),
        SubtitleCue(20.27, 22.897, "- Nhiều cách ra đi.\n- Amen."),
      ),
      cues,
    )
  }

  /** VSMov serves SubRip-style files under a `.vtt` name and WEBVTT header. */
  @Test
  fun parsesSubRipTimestampsAndNumberedCuesInsideWebVtt() {
    val cues = parseSubtitleCues("WEBVTT\r\n\r\n1\r\n00:00:37,500 --> 00:00:42,000\r\n   TROY   \r\n\r\n2\r\n01:02:03,4 --> 01:02:05,000\r\n3,200 năm trước...\r\n")
    assertEquals(
      listOf(
        SubtitleCue(37.5, 42.0, "TROY"),
        SubtitleCue(3723.4, 3725.0, "3,200 năm trước..."),
      ),
      cues,
    )
  }

  @Test
  fun stripsStylingTagsAndDropsEmptyCues() {
    val cues = parseSubtitleCues("WEBVTT\n\n00:01.000 --> 00:02.000 line:90%\n<i>Nghiêng</i> {\\an8}chữ\n\n00:03.000 --> 00:04.000\n<b></b>\n")
    assertEquals(listOf(SubtitleCue(1.0, 2.0, "Nghiêng chữ")), cues)
  }

  @Test
  fun joinsOverlappingCuesAndTreatsEndAsExclusive() {
    val cues = parseSubtitleCues("WEBVTT\n\n00:01.000 --> 00:03.000\nMột\n\n00:02.000 --> 00:04.000\nHai\n")
    assertEquals("", cueTextAt(cues, 0.5))
    assertEquals("Một\nHai", cueTextAt(cues, 2.5))
    assertEquals("Hai", cueTextAt(cues, 3.0))
  }
}
