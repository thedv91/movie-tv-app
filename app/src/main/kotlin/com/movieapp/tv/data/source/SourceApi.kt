package com.movieapp.tv.data.source

import com.movieapp.tv.data.tryOrNull
import kotlinx.serialization.json.JsonElement

/**
 * One source's JSON API behind its primary base url and any mirrors of the same API.
 * Vietnamese catalogues move domains often; a request that fails on one base url is retried on
 * the next. Every failure counts, HTTP errors included, because a dead domain often still
 * answers: with a 404 from a bare web server, or with a parked page that is not JSON. The base
 * url that last answered goes first on later calls and keeps that place until it fails, so once
 * a mirror has answered, a dead primary costs nothing more. Requests already in flight before
 * that each wait out their own [SOURCE_TIMEOUT_MS] on the primary, and a request that finds
 * every base url down waits that long once per base url before the fallback chain moves on.
 */
class SourceApi(private val http: HttpJson, primary: String, vararg mirrors: String) {
  private val baseUrls = listOf(primary) + mirrors

  @Volatile private var lastAnswered = 0

  suspend fun get(path: String, params: QueryParams = emptyMap()): JsonElement {
    val order = baseUrls.indices.map { (lastAnswered + it) % baseUrls.size }
    for (index in order.dropLast(1)) {
      tryOrNull { http.getJson(baseUrls[index], path, params) }?.let {
        lastAnswered = index
        return it
      }
    }
    // The last base url's own error reaches the caller, so the fallback chain sees why it failed.
    return http.getJson(baseUrls[order.last()], path, params).also { lastAnswered = order.last() }
  }
}
