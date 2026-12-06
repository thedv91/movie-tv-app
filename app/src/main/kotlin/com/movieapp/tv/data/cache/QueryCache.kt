package com.movieapp.tv.data.cache

import com.movieapp.tv.data.tryOrNull
import com.movieapp.tv.data.store.KeyValueStore
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** What a screen renders for one query. */
sealed interface Loadable<out T> {
  data object Loading : Loadable<Nothing>
  data class Ready<T>(val data: T) : Loadable<T>
  data class Failed(val error: Throwable) : Loadable<Nothing>
}

/**
 * One cached request. [key] must include everything the answer depends on, the lead
 * source above all: a key without it serves the previous source's data after a switch.
 * [persisted] queries are also written to disk so a cold start renders from them.
 */
class Query<T : Any>(
  val key: String,
  val staleMs: Long,
  val persisted: KSerializer<T>? = null,
  val fetch: suspend () -> T,
)

/** Persisted answers older than this are ignored on a cold start. */
private const val PERSIST_MAX_AGE_MS = 30 * 60 * 1000L

/** A failed fetch is retried twice, after 1 s and 2 s, before the error reaches the screen. */
private const val RETRIES = 2

/**
 * Stale-while-revalidate cache with the semantics the React Native build got from
 * React Query: a fresh entry is served without a request; a stale one is served at once
 * and refetched behind it; concurrent requests for one key share a single fetch; a
 * failed refetch keeps the data already on screen.
 */
class QueryCache(
  private val disk: KeyValueStore,
  parentScope: CoroutineScope,
  private val now: () -> Long = System::currentTimeMillis,
  private val retryDelayMs: (attempt: Int) -> Long = { attempt -> 1000L shl attempt },
) {
  private class Entry(val value: Any, val fetchedAt: Long)

  @Serializable
  private class DiskEntry(val fetchedAt: Long, val value: JsonElement)

  /** A supervisor, so one failed fetch neither cancels the others nor the caller's scope. */
  private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
  private val json = Json { ignoreUnknownKeys = true }
  private val entries = ConcurrentHashMap<String, Entry>()
  private val inFlight = ConcurrentHashMap<String, Deferred<Any>>()

  fun <T : Any> observe(query: Query<T>): Flow<Loadable<T>> = flow {
    val cached = peek(query)
    if (cached != null) {
      emit(Loadable.Ready(cached.value.unsafeCast<T>()))
      if (!isStale(cached, query)) return@flow
    } else {
      emit(Loadable.Loading)
    }
    try {
      emit(Loadable.Ready(fetchShared(query)))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (cached == null) emit(Loadable.Failed(e))
    }
  }

  /** What a screen can draw this frame, before [observe] delivers anything: cached data or a loading state. */
  fun <T : Any> snapshot(query: Query<T>): Loadable<T> = peek(query)?.let { Loadable.Ready(it.value.unsafeCast<T>()) } ?: Loadable.Loading

  /** The cached value when fresh, otherwise a fetch. */
  suspend fun <T : Any> get(query: Query<T>): T {
    val cached = peek(query)
    if (cached != null && !isStale(cached, query)) return cached.value.unsafeCast()
    return fetchShared(query)
  }

  /** Warms the cache for a screen the viewer is likely to open next. Failures are dropped; the screen will retry. */
  fun prefetch(query: Query<*>) {
    scope.launch { tryOrNull { get(query) } }
  }

  private fun isStale(entry: Entry, query: Query<*>) = now() - entry.fetchedAt >= query.staleMs

  private fun <T : Any> peek(query: Query<T>): Entry? {
    entries[query.key]?.let { return it }
    val serializer = query.persisted ?: return null
    val raw = disk.getString(query.key) ?: return null
    val stored = runCatching { json.decodeFromString(DiskEntry.serializer(), raw) }.getOrNull() ?: return null
    if (now() - stored.fetchedAt >= PERSIST_MAX_AGE_MS) return null
    val value = runCatching { json.decodeFromJsonElement(serializer, stored.value) }.getOrNull() ?: return null
    return Entry(value, stored.fetchedAt).also { entries[query.key] = it }
  }

  private suspend fun <T : Any> fetchShared(query: Query<T>): T {
    val deferred = inFlight.computeIfAbsent(query.key) {
      scope.async {
        try {
          fetchWithRetry(query).also { store(query, it) }
        } finally {
          inFlight.remove(query.key)
        }
      }
    }
    return deferred.await().unsafeCast()
  }

  private suspend fun <T : Any> fetchWithRetry(query: Query<T>): T {
    var attempt = 0
    while (true) {
      try {
        return query.fetch()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (attempt >= RETRIES) throw e
        delay(retryDelayMs(attempt))
        attempt++
      }
    }
  }

  private fun <T : Any> store(query: Query<T>, value: T) {
    val fetchedAt = now()
    entries[query.key] = Entry(value, fetchedAt)
    val serializer = query.persisted ?: return
    // The disk copy only speeds up a cold start. Failing to write it (a NaN rating cannot be
    // encoded, for one) must not turn an answer already fetched into an error.
    try {
      val entry = DiskEntry(fetchedAt, json.encodeToJsonElement(serializer, value))
      disk.putString(query.key, json.encodeToString(DiskEntry.serializer(), entry))
    } catch (_: Exception) {
    }
  }
}

@Suppress("UNCHECKED_CAST")
private fun <T> Any.unsafeCast(): T = this as T
