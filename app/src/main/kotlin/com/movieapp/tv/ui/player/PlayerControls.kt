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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.Muted
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/** How often the visible bar reads the clock; time itself is never held in Compose state. */
private const val CLOCK_POLL_MS = 500L
private const val THUMB_SIZE = 22
private const val BUBBLE_WIDTH = 120
private val PillShape = RoundedCornerShape(8.dp)

/** Focus targets of the control bar, so the screen can put focus back where it belongs. */
class ControlFocus {
  val seekBar = FocusRequester()
  val playPause = FocusRequester()
  val episodes = FocusRequester()
  val speed = FocusRequester()
  val subtitles = FocusRequester()
}

/**
 * Title and the wall clock on top, seek bar and buttons at the bottom, faded in and out.
 * Hidden buttons leave the focus tree; the seek bar stays in it as the resting focus so
 * remote keys always reach the player.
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
  /** "2/16" on the episodes button. */
  episodePosition: String?,
  subtitleLabel: String?,
  nextEpisodeLabel: String?,
) {
  val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "controls")
  val buttonModifier = Modifier
    .focusProperties { canFocus = visible }
    .onFocusChanged { onButtonFocused(it.hasFocus) }
  // Only the leaf composables below read it, so a poll tick redraws the times and the bar, not the buttons.
  val snapshot = rememberClockSnapshot(visible, clock)
  Column(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, verticalArrangement = Arrangement.SpaceBetween) {
    Row(
      Modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
        .padding(start = 48.dp, end = 48.dp, top = 26.dp, bottom = 72.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrEmpty()) Text(subtitle, color = Color(0xFFD4D4D8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      WallClock(snapshot, speed)
    }
    Column(
      Modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
        .padding(start = 48.dp, end = 48.dp, top = 96.dp, bottom = 26.dp),
      verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
      SeekBar(
        snapshot = snapshot,
        seekIndicator = seekIndicator,
        modifier = Modifier
          .focusRequester(focus.seekBar)
          // Down lands on play/pause rather than whichever button sits under the thumb.
          .focusProperties { down = focus.playPause }
          .onFocusChanged { onSeekBarFocused(it.isFocused) },
      )
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlaybackTimes(snapshot, seekIndicator, Modifier.weight(1f))
        ControlPill(
          onClick = onPlayPause,
          modifier = buttonModifier.focusRequester(focus.playPause),
          icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
          iconDescription = if (isPlaying) "Tạm dừng" else "Phát",
        )
        ControlPill(onClick = onRestart, modifier = buttonModifier, icon = Icons.Filled.Replay, iconDescription = "Phát lại từ đầu")
        if (onOpenEpisodes != null) ControlPill(onClick = onOpenEpisodes, modifier = buttonModifier.focusRequester(focus.episodes), label = "Tập", value = episodePosition)
        if (onOpenSubtitles != null) ControlPill(onClick = onOpenSubtitles, modifier = buttonModifier.focusRequester(focus.subtitles), label = "Phụ đề", value = subtitleLabel)
        ControlPill(onClick = onOpenSpeed, modifier = buttonModifier.focusRequester(focus.speed), label = "Tốc độ", value = "${speedLabel(speed)}×")
        if (onNextEpisode != null) {
          ControlPill(onClick = onNextEpisode, modifier = buttonModifier, value = nextEpisodeLabel ?: "Tập tiếp theo", trailingIcon = Icons.Filled.SkipNext)
        }
      }
    }
  }
}

/** Polls the player while the controls show; time itself is never held in Compose state otherwise. */
@Composable
private fun rememberClockSnapshot(visible: Boolean, clock: () -> PlaybackClock): State<PlaybackClock> {
  val snapshot = remember { mutableStateOf(PlaybackClock(0.0, 0.0, 0.0)) }
  LaunchedEffect(visible) {
    while (visible) {
      snapshot.value = clock()
      delay(CLOCK_POLL_MS)
    }
  }
  return snapshot
}

private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun WallClock(snapshot: State<PlaybackClock>, speed: Float) {
  Text(wallClockLabel(snapshot.value, speed), color = Color(0xFFE4E4E7), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}

/** "0:30 / 1:09:06", showing the pending target while a seek is in flight. */
@Composable
private fun PlaybackTimes(snapshot: State<PlaybackClock>, seekIndicator: SeekIndicator?, modifier: Modifier) {
  Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(formatTime(seekIndicator?.targetSeconds ?: snapshot.value.currentSeconds), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Text("/ ${formatTime(snapshot.value.durationSeconds)}", color = Muted, fontSize = 11.sp)
  }
}

/** "21:42 · xong lúc 22:00": the time now, and when the episode ends at the current speed. */
private fun wallClockLabel(snapshot: PlaybackClock, speed: Float): String {
  val now = LocalTime.now()
  val remaining = snapshot.durationSeconds - snapshot.currentSeconds
  if (snapshot.durationSeconds <= 0 || remaining <= 0) return now.format(ClockFormat)
  val endsAt = now.plusSeconds((remaining / speed).toLong())
  return "${now.format(ClockFormat)} · xong lúc ${endsAt.format(ClockFormat)}"
}

/** A control button: an icon, a muted label with its value ("Tốc độ 1×"), or both. */
@Composable
private fun ControlPill(
  onClick: () -> Unit,
  modifier: Modifier,
  icon: ImageVector? = null,
  iconDescription: String? = null,
  label: String? = null,
  value: String? = null,
  trailingIcon: ImageVector? = null,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.height(30.dp),
    shape = ClickableSurfaceDefaults.shape(PillShape),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = Color.White.copy(alpha = 0.12f),
      contentColor = Color.White,
      focusedContainerColor = Color.White,
      focusedContentColor = Color.Black,
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
  ) {
    Row(
      Modifier.height(30.dp).padding(horizontal = if (label == null && value == null) 9.dp else 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (icon != null) Icon(icon, contentDescription = iconDescription, modifier = Modifier.size(16.dp))
      if (label != null) Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LocalContentColor.current.copy(alpha = 0.7f))
      if (value != null) Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
      if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(14.dp))
    }
  }
}

data class PlaybackClock(val currentSeconds: Double, val bufferedSeconds: Double, val durationSeconds: Double)

/** Presentation only: shows live time, or the pending target while a seek gesture is in flight. */
@Composable
private fun SeekBar(snapshot: State<PlaybackClock>, seekIndicator: SeekIndicator?, modifier: Modifier) {
  var focused by remember { mutableStateOf(false) }
  val clock = snapshot.value
  val total = clock.durationSeconds
  val shown = seekIndicator?.targetSeconds ?: clock.currentSeconds
  val played = ratio(shown, total)
  val buffered = ratio(clock.bufferedSeconds, total)

  Column(
    modifier
      .onFocusChanged { focused = it.isFocused }
      .semantics { contentDescription = "Thanh tua" }
      .focusable(),
  ) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
      val trackWidth = maxWidth
      val thumbX = trackWidth * played
      Box(Modifier.fillMaxWidth().height(26.dp)) {
        if (seekIndicator != null) {
          val bubbleX = (thumbX - (BUBBLE_WIDTH / 2).dp).coerceIn(0.dp, (trackWidth - BUBBLE_WIDTH.dp).coerceAtLeast(0.dp))
          val offset = seekIndicator.offsetSeconds
          val change = if (offset == 0) "" else " · ${if (offset > 0) "+" else "−"}${formatTime(kotlin.math.abs(offset).toDouble())}"
          Box(
            Modifier.offset(x = bubbleX).width(BUBBLE_WIDTH.dp).background(Color.White, RoundedCornerShape(5.dp)).padding(vertical = 3.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(formatTime(seekIndicator.targetSeconds) + change, color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
      val thumbX = maxWidth * played
      Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f), CircleShape)) {
        Box(Modifier.fillMaxWidth(buffered).height(4.dp).background(Color.White.copy(alpha = 0.45f), CircleShape))
        Box(Modifier.fillMaxWidth(played).height(4.dp).background(Accent, CircleShape))
      }
      if (focused || seekIndicator != null) {
        Box(
          Modifier.offset(x = thumbX - (THUMB_SIZE / 2).dp).size(THUMB_SIZE.dp)
            .border(BorderStroke(3.dp, Color.White.copy(alpha = 0.35f)), CircleShape)
            .padding(3.dp)
            .background(Color.White, CircleShape),
        )
      }
    }
  }
}

private fun ratio(seconds: Double, total: Double): Float = if (total <= 0) 0f else (seconds / total).toFloat().coerceIn(0f, 1f)
