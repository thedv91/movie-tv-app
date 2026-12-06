package com.movieapp.tv.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.movieapp.tv.ui.theme.Accent
import kotlinx.coroutines.delay

/** How often the visible bar reads the clock; time itself is never held in Compose state. */
private const val CLOCK_POLL_MS = 500L
private const val THUMB_SIZE = 18
private const val BUBBLE_WIDTH = 132

/** Focus targets of the control bar, so the screen can put focus back where it belongs. */
class ControlFocus {
  val seekBar = FocusRequester()
  val playPause = FocusRequester()
  val episodes = FocusRequester()
  val speed = FocusRequester()
  val subtitles = FocusRequester()
}

/**
 * Title on top, seek bar and buttons at the bottom, faded in and out. Hidden buttons
 * leave the focus tree; the seek bar stays in it as the resting focus so remote keys
 * always reach the player.
 */
@Composable
fun ControlsOverlay(
  visible: Boolean,
  focus: ControlFocus,
  title: String,
  subtitle: String?,
  isPlaying: Boolean,
  speed: Float,
  clock: () -> PlaybackClock,
  seekIndicator: SeekIndicator?,
  onSeekBarFocused: (Boolean) -> Unit,
  onButtonFocused: (Boolean) -> Unit,
  onPlayPause: () -> Unit,
  onRestart: () -> Unit,
  onNextEpisode: (() -> Unit)?,
  onOpenEpisodes: (() -> Unit)?,
  onOpenSpeed: () -> Unit,
  onOpenSubtitles: (() -> Unit)?,
) {
  val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "controls")
  val buttonModifier = Modifier
    .focusProperties { canFocus = visible }
    .onFocusChanged { onButtonFocused(it.hasFocus) }
  Column(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, verticalArrangement = Arrangement.SpaceBetween) {
    Column(
      Modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)))
        .padding(start = 48.dp, end = 48.dp, top = 40.dp, bottom = 96.dp),
    ) {
      Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (!subtitle.isNullOrEmpty()) Text(subtitle, color = Color.White.copy(alpha = 0.7f), fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
    Column(
      Modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
        .padding(start = 48.dp, end = 48.dp, top = 96.dp, bottom = 24.dp),
    ) {
      SeekBar(
        visible = visible,
        clock = clock,
        seekIndicator = seekIndicator,
        modifier = Modifier
          .focusRequester(focus.seekBar)
          // Down lands on play/pause rather than whichever button sits under the thumb.
          .focusProperties { down = focus.playPause }
          .onFocusChanged { onSeekBarFocused(it.isFocused) },
      )
      Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Row {
          ControlIconButton(
            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            if (isPlaying) "Tạm dừng" else "Phát",
            onPlayPause,
            buttonModifier.focusRequester(focus.playPause),
          )
          ControlIconButton(Icons.Filled.SkipPrevious, "Phát lại từ đầu", onRestart, buttonModifier)
          if (onNextEpisode != null) ControlIconButton(Icons.Filled.SkipNext, "Tập tiếp theo", onNextEpisode, buttonModifier)
        }
        Row {
          if (onOpenEpisodes != null) ControlIconButton(Icons.Filled.PhotoLibrary, "Danh sách tập", onOpenEpisodes, buttonModifier.focusRequester(focus.episodes))
          if (onOpenSubtitles != null) ControlIconButton(Icons.Filled.Subtitles, "Phụ đề", onOpenSubtitles, buttonModifier.focusRequester(focus.subtitles))
          ControlIconButton(Icons.Filled.Speed, if (speed == 1f) "Tốc độ" else "Tốc độ ${speedLabel(speed)}×", onOpenSpeed, buttonModifier.focusRequester(focus.speed))
        }
      }
    }
  }
}

data class PlaybackClock(val currentSeconds: Double, val bufferedSeconds: Double, val durationSeconds: Double)

/** Presentation only: shows live time, or the pending target while a seek gesture is in flight. */
@Composable
private fun SeekBar(visible: Boolean, clock: () -> PlaybackClock, seekIndicator: SeekIndicator?, modifier: Modifier) {
  var focused by remember { mutableStateOf(false) }
  var snapshot by remember { mutableStateOf(PlaybackClock(0.0, 0.0, 0.0)) }
  LaunchedEffect(visible) {
    while (visible) {
      snapshot = clock()
      delay(CLOCK_POLL_MS)
    }
  }
  val total = snapshot.durationSeconds
  val shown = seekIndicator?.targetSeconds ?: snapshot.currentSeconds
  val played = ratio(shown, total)
  val buffered = ratio(snapshot.bufferedSeconds, total)

  Column(
    modifier
      .onFocusChanged { focused = it.isFocused }
      .semantics { contentDescription = "Thanh tua" }
      .focusable(),
  ) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
      val trackWidth = maxWidth
      val thumbX = trackWidth * played
      Box(Modifier.fillMaxWidth().height(48.dp)) {
        if (seekIndicator != null) {
          val bubbleX = (thumbX - (BUBBLE_WIDTH / 2).dp).coerceIn(0.dp, (trackWidth - BUBBLE_WIDTH.dp).coerceAtLeast(0.dp))
          Box(
            Modifier.offset(x = bubbleX).width(BUBBLE_WIDTH.dp).background(Color.White, RoundedCornerShape(6.dp)).padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(formatTime(seekIndicator.targetSeconds), color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
      val thumbX = maxWidth * played
      Box(Modifier.fillMaxWidth().height(if (focused) 6.dp else 4.dp).background(Color.White.copy(alpha = 0.25f), CircleShape)) {
        Box(Modifier.fillMaxWidth(buffered).height(if (focused) 6.dp else 4.dp).background(Color.White.copy(alpha = 0.4f), CircleShape))
        Box(Modifier.fillMaxWidth(played).height(if (focused) 6.dp else 4.dp).background(Accent, CircleShape))
      }
      if (focused || seekIndicator != null) {
        Box(
          Modifier.offset(x = thumbX - (THUMB_SIZE / 2).dp).size(THUMB_SIZE.dp)
            .background(Accent, CircleShape)
            .border(BorderStroke(3.dp, Color.White), CircleShape),
        )
      }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
      Row {
        Text(formatTime(shown), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        if (seekIndicator != null && seekIndicator.offsetSeconds != 0) {
          val sign = if (seekIndicator.offsetSeconds > 0) "+" else "−"
          Text("  $sign${formatTime(kotlin.math.abs(seekIndicator.offsetSeconds).toDouble())}", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
        }
      }
      Text("−${formatTime(maxOf(0.0, total - shown))}", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
    }
  }
}

private fun ratio(seconds: Double, total: Double): Float = if (total <= 0) 0f else (seconds / total).toFloat().coerceIn(0f, 1f)
