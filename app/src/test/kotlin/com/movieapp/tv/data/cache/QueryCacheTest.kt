package com.movieapp.tv.data.cache

import com.movieapp.tv.data.store.InMemoryStore
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Test

class QueryCacheTest {
  private var clock = 0L
  private val disk = InMemoryStore()

  private fun TestScope.cache() = QueryCache(disk, backgroundScope, now = { clock }, retryDelayMs = { 0 })

  private fun query(answers: MutableList<() -> String>, calls: IntArray, persisted: Boolean = false) =
    Query("k", staleMs = 1000, persisted = if (persisted) String.serializer() else null) {
      calls[0]++
      answers.removeAt(0)()
    }

  @Test
  fun aFreshEntryIsServedWithoutARequest() = runTest {
    val cache = cache()
    val calls = intArrayOf(0)
    val q = query(mutableListOf({ "a" }), calls)
    assertEquals(listOf(Loadable.Loading, Loadable.Ready("a")), cache.observe(q).toList())
    clock = 999
    assertEquals(listOf(Loadable.Ready("a")), cache.observe(q).toList())
    assertEquals(1, calls[0])
  }

  @Test
  fun aStaleEntryIsServedAtOnceThenRefetched() = runTest {
    val cache = cache()
    val calls = intArrayOf(0)
    val q = query(mutableListOf({ "a" }, { "b" }), calls)
    cache.observe(q).toList()
    clock = 1000
    assertEquals(listOf(Loadable.Ready("a"), Loadable.Ready("b")), cache.observe(q).toList())
    assertEquals(2, calls[0])
  }

  @Test
  fun aFailedRefetchKeepsTheDataOnScreen() = runTest {
    val cache = cache()
    val calls = intArrayOf(0)
    val fail: () -> String = { throw IOException("down") }
    val q = query(mutableListOf({ "a" }, fail, fail, fail), calls)
    cache.observe(q).toList()
    clock = 5000
    assertEquals(listOf(Loadable.Ready("a")), cache.observe(q).toList())
    assertEquals(4, calls[0])
  }

  @Test
  fun aFetchIsRetriedTwiceBeforeTheErrorShows() = runTest {
    val cache = cache()
    val calls = intArrayOf(0)
    val fail: () -> String = { throw IOException("down") }
    val states = cache.observe(query(mutableListOf(fail, fail, fail), calls)).toList()
    assertEquals(3, calls[0])
    assertEquals(Loadable.Loading, states[0])
    assertEquals("down", (states[1] as Loadable.Failed).error.message)
  }

  @Test
  fun aThirdAttemptCanStillSucceed() = runTest {
    val cache = cache()
    val fail: () -> String = { throw IOException("down") }
    assertEquals(Loadable.Ready("ok"), cache.observe(query(mutableListOf(fail, fail, { "ok" }), intArrayOf(0))).toList().last())
  }

  @Test
  fun concurrentRequestsShareOneFetch() = runTest {
    val cache = cache()
    var calls = 0
    val q = Query("k", 1000) {
      calls++
      delay(100)
      "a"
    }
    val results = List(3) { async { cache.get(q) } }.awaitAll()
    assertEquals(listOf("a", "a", "a"), results)
    assertEquals(1, calls)
  }

  @Test
  fun aPersistedEntryServesAColdStartJustUnderThirtyMinutes() = runTest {
    cache().get(query(mutableListOf({ "a" }), intArrayOf(0), persisted = true))
    clock = 30 * 60 * 1000L - 1
    assertEquals(Loadable.Ready("a"), cache().observe(query(mutableListOf({ "b" }), intArrayOf(0), persisted = true)).toList().first())
  }

  @Test
  fun aPersistedEntryIsIgnoredAtThirtyMinutes() = runTest {
    cache().get(query(mutableListOf({ "a" }), intArrayOf(0), persisted = true))
    clock = 30 * 60 * 1000L
    assertEquals(listOf(Loadable.Loading, Loadable.Ready("b")), cache().observe(query(mutableListOf({ "b" }), intArrayOf(0), persisted = true)).toList())
  }

  @Test
  fun aNonPersistedQueryNeverTouchesDisk() = runTest {
    cache().get(query(mutableListOf({ "a" }), intArrayOf(0)))
    assertEquals(null, disk.getString("k"))
  }

  @Test
  fun anAnswerThatCannotBeWrittenToDiskStillReachesTheScreen() = runTest {
    val cache = cache()
    val q = Query("nan", staleMs = 1000, persisted = Double.serializer()) { Double.NaN }
    assertEquals(listOf(Loadable.Loading, Loadable.Ready(Double.NaN)), cache.observe(q).toList())
    assertEquals(null, disk.getString("nan"))
  }
}
