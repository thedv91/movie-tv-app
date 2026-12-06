package com.movieapp.tv.data.source

import com.movieapp.tv.domain.SourceId
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FromSourcesTest {
  private fun source(id: SourceId, home: (suspend () -> List<String>)?) = id to home

  private suspend fun chain(vararg entries: Pair<SourceId, (suspend () -> List<String>)?>, calls: MutableList<SourceId> = mutableListOf()): List<String> =
    fromSources(entries.map { MovieSource(it.first) }, List<String>::isEmpty) { s ->
      val endpoint = entries.first { it.first == s.id }.second ?: return@fromSources null
      calls += s.id
      endpoint()
    }

  @Test
  fun theChainHoldsEveryEnabledSourceInDefaultOrder() {
    assertEquals(listOf(SourceId.KKPHIM, SourceId.VSMOV, SourceId.NGUONC), movieSources(HttpJson(OkHttpClient())).map { it.id })
  }

  @Test
  fun ledByMovesThePreferredSourceFirstAndKeepsTheRestInOrder() {
    val sources = listOf(MovieSource(SourceId.KKPHIM), MovieSource(SourceId.VSMOV), MovieSource(SourceId.NGUONC))
    assertEquals(listOf(SourceId.NGUONC, SourceId.KKPHIM, SourceId.VSMOV), sources.ledBy(SourceId.NGUONC).map { it.id })
  }

  @Test
  fun skipsSourcesWithoutTheEndpointAndStopsAtTheFirstNonEmptyAnswer() = runTest {
    val calls = mutableListOf<SourceId>()
    val result = chain(source(SourceId.VSMOV, null), source(SourceId.KKPHIM) { listOf("a") }, source(SourceId.NGUONC) { listOf("b") }, calls = calls)
    assertEquals(listOf("a"), result)
    assertEquals(listOf(SourceId.KKPHIM), calls)
  }

  @Test
  fun anErrorOrEmptyAnswerFallsThroughToTheNextSource() = runTest {
    assertEquals(listOf("c"), chain(source(SourceId.KKPHIM) { throw IOException("down") }, source(SourceId.VSMOV) { emptyList() }, source(SourceId.NGUONC) { listOf("c") }))
  }

  @Test
  fun anEmptyAnswerFromAReachableSourceWinsOverAnError() = runTest {
    assertEquals(emptyList<String>(), chain(source(SourceId.KKPHIM) { emptyList() }, source(SourceId.VSMOV) { throw IOException("down") }))
  }

  @Test
  fun rethrowsTheLastErrorWhenEverySourceFails() {
    val error = assertThrows(IOException::class.java) {
      kotlinx.coroutines.runBlocking {
        chain(source(SourceId.KKPHIM) { throw IOException("first") }, source(SourceId.VSMOV) { throw IOException("last") })
      }
    }
    assertEquals("last", error.message)
  }
}
