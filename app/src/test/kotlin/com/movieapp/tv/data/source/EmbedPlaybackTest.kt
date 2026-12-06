package com.movieapp.tv.data.source

import com.movieapp.tv.domain.SourceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbedPlaybackTest {
  @Test
  fun readsPositionDurationPausedAndAdBreakFromTheScriptResult() {
    assertEquals(EmbedVideoState(612.5, 6869.08, false, false), parseEmbedVideoState("[612.5,6869.08,false,false]"))
    assertEquals(EmbedVideoState(0.0, 131.24, true, true), parseEmbedVideoState("[0,131.24,true,true]"))
  }

  @Test
  fun aDurationNotLoadedYetReadsAsZero() {
    // NaN serialises to null in the JSON evaluateJavascript hands back.
    assertEquals(EmbedVideoState(0.0, 0.0, true, false), parseEmbedVideoState("[0,null,true,false]"))
  }

  @Test
  fun aPageWithNoPlayerOrAMalformedResultReadsAsNull() {
    assertNull(parseEmbedVideoState("null"))
    assertNull(parseEmbedVideoState(null))
    assertNull(parseEmbedVideoState(""))
    assertNull(parseEmbedVideoState("[1,2,false]"))
    assertNull(parseEmbedVideoState("[\"a\",2,false,false]"))
    assertNull(parseEmbedVideoState("[1,2,\"no\",false]"))
    assertNull(parseEmbedVideoState("[1,2,false,null]"))
    assertNull(parseEmbedVideoState("{\"t\":1}"))
  }

  @Test
  fun onlyHttpsEmbedUrlsWithAHostArePlayable() {
    assertTrue(isPlayableEmbedUrl("https://embed10.streamc.xyz/embed.php?hash=56d306ce8c8462a272411fd200a6071b"))
    assertTrue(isPlayableEmbedUrl("HTTPS://player.phimapi.com/player/?url=x"))
    assertFalse(isPlayableEmbedUrl("http://embed10.streamc.xyz/embed.php?hash=56d3"))
    assertFalse(isPlayableEmbedUrl("file:///data/data/com.movieapp.tv/files/mmkv"))
    assertFalse(isPlayableEmbedUrl("javascript:alert(1)"))
    assertFalse(isPlayableEmbedUrl("https:///no-host"))
    assertFalse(isPlayableEmbedUrl(""))
    assertFalse(isPlayableEmbedUrl("not a url"))
  }

  @Test
  fun onlyNguoncEmbedsAskForTheCatalogueSiteAsReferer() {
    assertEquals("https://phim.nguonc.com/", embedReferer(SourceId.NGUONC))
    assertNull(embedReferer(SourceId.KKPHIM))
    assertNull(embedReferer(SourceId.VSMOV))
    assertNull(embedReferer(null))
  }
}
