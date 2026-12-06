package com.movieapp.tv.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val SEEK_INTERVAL_SECONDS = 10.0
private const val SEEK_ACCEL_INTERVAL_MS = 400L
private const val SEEK_COMMIT_DEBOUNCE_MS = 400L
private const val SEEK_INDICATOR_LINGER_MS = 600L

/** Held for under 2 s: 10 s per step; under 5 s more: 30 s; after that 60 s. */
private fun accelSeekSeconds(elapsedMs: Long): Double = when {
  elapsedMs < 2_000 -> 10.0
  elapsedMs < 7_000 -> 30.0
  else -> 60.0
}

/** A pending seek: [offsetSeconds] from where the gesture started, and the clamped target it would land on. */
data class SeekIndicator(val offsetSeconds: Int, val targetSeconds: Double)

/**
 * Rapid Left/Right taps add up to one pending offset and commit a single seek after a
 * short pause, so five quick taps are one +50 s seek instead of five buffer flushes.
 * Holding a key ramps the offset through the acceleration tiers and commits on release.
 */
class SeekController(
  private val scope: CoroutineScope,
  private val currentSeconds: () -> Double,
  private val durationSeconds: () -> Double,
  private val seek: (Double) -> Unit,
  private val onActivity: () -> Unit,
) {
  var indicator by mutableStateOf<SeekIndicator?>(null)
    private set

  private var pending = 0.0
  private var base: Double? = null
  private var commitJob: Job? = null
  private var lingerJob: Job? = null
  private var holdJob: Job? = null

  /** True between a held key's first repeat and its release. */
  val isHolding: Boolean get() = holdJob != null

  fun seekBy(deltaSeconds: Double) {
    lingerJob?.cancel()
    ensureBase()
    pending += deltaSeconds
    refreshIndicator()
    commitJob?.cancel()
    commitJob = scope.launch {
      delay(SEEK_COMMIT_DEBOUNCE_MS)
      commit()
    }
  }

  fun startHold(forward: Boolean) {
    commitJob?.cancel()
    holdJob?.cancel()
    lingerJob?.cancel()
    ensureBase()
    val sign = if (forward) 1 else -1
    val startedAt = System.currentTimeMillis()
    holdJob = scope.launch {
      while (true) {
        pending += sign * accelSeekSeconds(System.currentTimeMillis() - startedAt)
        refreshIndicator()
        delay(SEEK_ACCEL_INTERVAL_MS)
      }
    }
  }

  fun endHold() {
    holdJob?.cancel()
    holdJob = null
    if (base != null) commit()
  }

  private fun commit() {
    commitJob = null
    if (base == null) return
    seek(target())
    pending = 0.0
    base = null
    lingerJob?.cancel()
    lingerJob = scope.launch {
      delay(SEEK_INDICATOR_LINGER_MS)
      indicator = null
    }
  }

  private fun ensureBase() {
    if (base == null) base = currentSeconds()
  }

  private fun target(): Double {
    val raw = (base ?: currentSeconds()) + pending
    val duration = durationSeconds()
    return raw.coerceIn(0.0, if (duration > 0) duration else maxOf(raw, 0.0))
  }

  private fun refreshIndicator() {
    val target = target()
    indicator = SeekIndicator((target - (base ?: currentSeconds())).roundToInt(), target)
    onActivity()
  }
}
