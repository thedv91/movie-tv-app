package com.movieapp.tv.data.source

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * A fallback chain only helps when a dead source gives up quickly. Without a total
 * timeout a request waits on the OS default (about 2 minutes) and the chain stalls on
 * the first unreachable host instead of moving on.
 */
const val SOURCE_TIMEOUT_MS = 8_000L

class HttpJson(baseClient: OkHttpClient) {
  private val client = baseClient.newBuilder().callTimeout(SOURCE_TIMEOUT_MS, TimeUnit.MILLISECONDS).build()

  suspend fun getJson(baseUrl: String, path: String, params: Map<String, String> = emptyMap()): JsonElement =
    Json.parseToJsonElement(getText(urlOf(baseUrl, path, params)))

  suspend fun getText(url: String): String {
    val call = client.newCall(Request.Builder().url(url).build())
    return call.await().use { response ->
      if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
      response.body.string()
    }
  }

  private fun urlOf(baseUrl: String, path: String, params: Map<String, String>): String {
    val builder = "${baseUrl.trimEnd('/')}/$path".toHttpUrl().newBuilder()
    params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
    return builder.build().toString()
  }
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
  continuation.invokeOnCancellation { cancel() }
  enqueue(
    object : Callback {
      override fun onResponse(call: Call, response: Response) = continuation.resume(response) { _, _, _ -> response.close() }

      override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)
    }
  )
}
