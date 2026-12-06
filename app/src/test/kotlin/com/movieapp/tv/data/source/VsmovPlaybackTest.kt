package com.movieapp.tv.data.source

import com.movieapp.tv.domain.SubtitleTrack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class VsmovPlaybackTest {
  private val embed = "https://v14.streamvsmov.com/video/dad02d42-6ffe-4c34-a8d1-5fc9f114d0f5"

  @Test
  fun pointsAtTheHlsPlaylistBehindAnEmbedPage() {
    assertEquals("https://v14.streamvsmov.com/stream/dad02d42-6ffe-4c34-a8d1-5fc9f114d0f5/master.m3u8", toVsmovStreamUrl(embed))
  }

  @Test
  fun returnsEmptyForOtherHosts() {
    assertEquals("", toVsmovStreamUrl("https://player.example.com/video/abc"))
    assertEquals("", toVsmovStreamUrl(null))
  }

  @Test
  fun readsTheSubtitleListFromTheInlinePlayerConfig() {
    val html = """
      const playerOptions = {
        logo: "",
        subtitles: [{"name":"vie 1","type":"local","url":"/video/dad02d42/subtitle/vie_1.vtt","code":"vie"},{"name":"eng 1","type":"local","url":"/video/dad02d42/subtitle/eng_1.vtt","code":"eng"}],
        audios: [],
      };
    """.trimIndent()
    assertEquals(
      listOf(
        SubtitleTrack("Tiếng Việt", "vie", "https://v14.streamvsmov.com/video/dad02d42/subtitle/vie_1.vtt"),
        SubtitleTrack("English", "eng", "https://v14.streamvsmov.com/video/dad02d42/subtitle/eng_1.vtt"),
      ),
      subtitlesInEmbedPage(embed, html),
    )
  }

  @Test
  fun yieldsNoTracksWhenThePageListsNoneOrChangedShape() {
    assertEquals(emptyList<SubtitleTrack>(), subtitlesInEmbedPage(embed, "subtitles: [],\n"))
    assertEquals(emptyList<SubtitleTrack>(), subtitlesInEmbedPage(embed, "<html>nothing here</html>"))
  }

  @Test
  fun readsTheRecordedEmbedPage() {
    val recordedEmbed = "https://v10.streamvsmov.com/video/7cd613f1-c408-4a3c-a108-b20684b7cdb7"
    val html = File("../fixtures/source-responses/vsmov/embed-page.html").readText()
    val tracks = subtitlesInEmbedPage(recordedEmbed, html)
    assertEquals(listOf("vie", "eng"), tracks.map { it.language })
    assertEquals(true, tracks.all { it.url.startsWith("https://v10.streamvsmov.com/video/") && it.url.endsWith(".vtt") })
  }
}
