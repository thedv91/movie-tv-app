package com.movieapp.tv.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf

/**
 * Scrolls a focused item to the middle of its list, for rows and for the Home column.
 * The default only nudges the item inside the viewport, which leaves a row jammed
 * under the floating header or against the bottom edge.
 */
@OptIn(ExperimentalFoundationApi::class)
val CenteredBringIntoViewSpec = object : BringIntoViewSpec {
  override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
    offset + size / 2f - containerSize / 2f
}

/**
 * Scrolls only as far as needed to show the focused item. Compose's TV default pins
 * focus at 30% of the viewport, which on a detail page scrolls the backdrop away the
 * moment its play button takes focus.
 */
@OptIn(ExperimentalFoundationApi::class)
val MinimalBringIntoViewSpec = object : BringIntoViewSpec {
  override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
    val trailingEdge = offset + size
    return when {
      offset >= 0 && trailingEdge <= containerSize -> 0f
      offset < 0 || size > containerSize -> offset
      else -> trailingEdge - containerSize
    }
  }
}

/** Focus requests can land before the target is laid out; such a request is skipped instead of crashing. */
fun FocusRequester.requestFocusIfAttached() {
  try {
    requestFocus()
  } catch (_: IllegalStateException) {
    // Not attached yet: the screen will take focus on its next request.
  }
}

/**
 * Left and Right stop at either end of a row instead of jumping to a card in a neighbouring row.
 * With [leftExits], Left at the start of the row leaves it, so it reaches the navigation rail
 * that sits left of every row on a top-level screen.
 */
fun Modifier.trapHorizontalFocus(leftExits: Boolean = false): Modifier = focusProperties {
  onExit = {
    val direction = requestedFocusDirection
    if (direction == FocusDirection.Right || (direction == FocusDirection.Left && !leftExits)) cancelFocusChange()
  }
}

/**
 * Remembers which item held focus, across leaving and re-entering a screen, so Back
 * lands on the card the viewer left from.
 */
class FocusMemory(private val key: MutableState<String?>) {
  val current: String? get() = key.value

  fun remember(itemKey: String) {
    key.value = itemKey
  }
}

/**
 * [resetKey] forgets the remembered item when it changes. Pass the lead source on a screen
 * whose items reload with it: a remembered key would otherwise take focus back from the rail
 * as soon as a reloaded card with the same id composes, since sources share ids.
 */
@Composable
fun rememberFocusMemory(initial: String? = null, resetKey: Any? = null): FocusMemory {
  val state = rememberSaveable(resetKey) { mutableStateOf(initial) }
  return remember(state) { FocusMemory(state) }
}

/**
 * Records focus on [itemKey] in [memory], and takes focus back once when the screen
 * re-enters composition with this item remembered.
 */
@Composable
fun Modifier.restorableFocus(memory: FocusMemory, itemKey: String): Modifier {
  val requester = remember { FocusRequester() }
  // Read unobserved: an observed read here would recompose every card on the screen each time focus moves.
  val shouldRestore = remember { Snapshot.withoutReadObservation { memory.current } == itemKey }
  LaunchedEffect(Unit) {
    if (shouldRestore) requester.requestFocusIfAttached()
  }
  return this
    .focusRequester(requester)
    .onFocusChanged { if (it.isFocused) memory.remember(itemKey) }
}
