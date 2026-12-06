package com.movieapp.tv.data

import kotlin.coroutines.cancellation.CancellationException

/**
 * The value of [block], or null when it throws. Unlike `runCatching`, cancellation passes
 * through, so a cancelled coroutine stops instead of carrying on with a null.
 */
inline fun <T> tryOrNull(block: () -> T): T? =
  try {
    block()
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    null
  }
