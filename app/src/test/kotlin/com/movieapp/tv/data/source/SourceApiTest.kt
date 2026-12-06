package com.movieapp.tv.data.source

import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceApiTest {
  private val primary = MockWebServer()
  private val mirror = MockWebServer()
  private val secondMirror = MockWebServer()
  private val http = HttpJson(OkHttpClient())

  @After
  fun tearDown() {
    primary.shutdown()
    mirror.shutdown()
    secondMirror.shutdown()
  }

  private fun MockWebServer.base() = url("/api").toString()

  private fun ok(value: String) = MockResponse().setBody("""{"from":"$value"}""")

  private suspend fun SourceApi.from(path: String) = get(path).obj()!!["from"]!!.jsonPrimitive.content

  @Test
  fun aFailingPrimaryFallsThroughToTheMirrorAndTheMirrorLeadsAfterwards() = runTest {
    primary.enqueue(MockResponse().setResponseCode(503))
    mirror.enqueue(ok("mirror"))
    mirror.enqueue(ok("mirror"))
    val api = SourceApi(http, primary.base(), mirror.base())

    assertEquals("mirror", api.from("home"))
    assertEquals("mirror", api.from("home"))
    assertEquals(1, primary.requestCount)
    assertEquals("/api/home", mirror.takeRequest().path)
  }

  @Test
  fun aMirrorThatAnswersInTheMiddleOfTheListLeadsAfterwards() = runTest {
    primary.enqueue(MockResponse().setResponseCode(503))
    mirror.enqueue(ok("mirror"))
    mirror.enqueue(ok("mirror"))
    val api = SourceApi(http, primary.base(), mirror.base(), secondMirror.base())

    assertEquals("mirror", api.from("home"))
    assertEquals("mirror", api.from("home"))
    assertEquals(1, primary.requestCount)
    assertEquals(0, secondMirror.requestCount)
  }

  @Test
  fun whenTheLeadingMirrorFailsThePrimaryIsTriedAgainAndLeadsAfterwards() = runTest {
    primary.enqueue(MockResponse().setResponseCode(503))
    mirror.enqueue(ok("mirror"))
    mirror.enqueue(MockResponse().setResponseCode(503))
    primary.enqueue(ok("primary"))
    primary.enqueue(ok("primary"))
    val api = SourceApi(http, primary.base(), mirror.base())

    assertEquals("mirror", api.from("home"))
    assertEquals("primary", api.from("home"))
    assertEquals("primary", api.from("home"))
    assertEquals(2, mirror.requestCount)
  }

  @Test
  fun aSingleBaseUrlAnswersOrSurfacesItsOwnError() = runTest {
    primary.enqueue(ok("primary"))
    primary.enqueue(MockResponse().setResponseCode(500))
    val api = SourceApi(http, primary.base())

    assertEquals("primary", api.from("home"))
    val error = runCatching { api.get("home") }.exceptionOrNull()
    assertTrue(error is IOException)
    assertEquals("HTTP 500 for ${primary.url("/api/home")}", error!!.message)
  }

  @Test
  fun aParkedDomainAnsweringHtmlCountsAsAFailure() = runTest {
    primary.enqueue(MockResponse().setBody("<html>This domain is for sale</html>"))
    mirror.enqueue(ok("mirror"))

    assertEquals("mirror", SourceApi(http, primary.base(), mirror.base()).from("home"))
  }

  @Test
  fun aHealthyPrimaryNeverTouchesTheMirror() = runTest {
    primary.enqueue(ok("primary"))

    assertEquals("primary", SourceApi(http, primary.base(), mirror.base()).from("home"))
    assertEquals(0, mirror.requestCount)
  }

  @Test
  fun whenEveryBaseUrlFailsTheLastErrorSurfacesForTheFallbackChain() = runTest {
    primary.enqueue(MockResponse().setResponseCode(500))
    mirror.enqueue(MockResponse().setResponseCode(404))

    val error = runCatching { SourceApi(http, primary.base(), mirror.base()).get("home") }.exceptionOrNull()

    assertTrue(error is IOException)
    assertEquals("HTTP 404 for ${mirror.url("/api/home")}", error!!.message)
  }
}
