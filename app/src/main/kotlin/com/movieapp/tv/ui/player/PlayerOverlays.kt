package com.movieapp.tv.ui.player

import com.movieapp.tv.ui.theme.Accent
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.data.store.COMPLETION_THRESHOLD
import com.movieapp.tv.data.subtitle.cueTextAt
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.SubtitleCue
import com.movieapp.tv.domain.SubtitleTrack
import com.movieapp.tv.ui.common.requestFocusIfAttached
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PanelBackground = Color(0xF20A0A0A)

@Composable
fun ResumeDialog(savedPosition: Double, savedDuration: Double, onResume: () -> Unit, onStartOver: () -> Unit, onBack: () -> Unit) {
  // Past the completion threshold, "Xem từ đầu" is the likely choice.
  val nearEnd = savedDuration > 0 && savedPosition / savedDuration > COMPLETION_THRESHOLD
  val resumeFocus = remember { FocusRequester() }
  val startOverFocus = remember { FocusRequester() }
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
    Column(
      Modifier.widthIn(min = 400.dp).background(Color(0xF21E1E1E), RoundedCornerShape(16.dp)).padding(40.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text("Xem tiếp?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
      Text("Bạn đã xem đến ${formatTime(savedPosition)}", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp, modifier = Modifier.padding(bottom = 32.dp))
      Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PlayerButton("Xem tiếp từ ${formatTime(savedPosition)}", onResume, Modifier.fillMaxWidth().focusRequester(resumeFocus), Icons.Filled.PlayArrow, focusScale = 1.08f)
        PlayerButton("Xem từ đầu", onStartOver, Modifier.fillMaxWidth().focusRequester(startOverFocus), Icons.Filled.Refresh, focusScale = 1.08f)
        PlayerButton("Quay lại", onBack, Modifier.fillMaxWidth())
      }
    }
  }
  LaunchedEffect(Unit) { (if (nearEnd) startOverFocus else resumeFocus).requestFocusIfAttached() }
}

@Composable
fun PlayerErrorOverlay(message: String?, onRetry: () -> Unit, onBack: () -> Unit) {
  val retryFocus = remember { FocusRequester() }
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
    Column(Modifier.width(420.dp).background(DialogColor, RoundedCornerShape(16.dp)).padding(24.dp)) {
      Text("Không phát được video", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 8.dp))
      if (message != null) Text(message, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 20.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlayerButton("Thử lại", onRetry, Modifier.focusRequester(retryFocus))
        PlayerButton("Quay lại", onBack)
      }
    }
  }
  LaunchedEffect(Unit) { retryFocus.requestFocusIfAttached() }
}

@Composable
fun EndedOverlay(
  onReplay: () -> Unit,
  onBack: () -> Unit,
  onNextEpisode: (() -> Unit)?,
  nextEpisodeTitle: String?,
  posterUrl: String?,
  countdownSeconds: Int?,
  onCancelCountdown: () -> Unit,
) {
  val primaryFocus = remember { FocusRequester() }
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
    if (onNextEpisode == null) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Đã phát xong", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          PlayerButton("Xem lại", onReplay, Modifier.focusRequester(primaryFocus), Icons.Filled.Refresh)
          PlayerButton("Quay lại", onBack)
        }
      }
    } else {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(60.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          PlayerButton("Xem lại", onReplay, icon = Icons.Filled.Refresh)
          PlayerButton("Quay lại", onBack)
        }
        Column(
          Modifier.width(280.dp)
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)), RoundedCornerShape(16.dp))
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text("TẬP TIẾP THEO", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(bottom = 12.dp))
          if (!posterUrl.isNullOrEmpty()) {
            AsyncImage(posterUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.padding(bottom = 12.dp).size(200.dp, 120.dp).clip(RoundedCornerShape(8.dp)))
          }
          if (!nextEpisodeTitle.isNullOrEmpty()) {
            Text(nextEpisodeTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
          }
          if (countdownSeconds != null && countdownSeconds > 0) {
            Text("Tự động phát sau $countdownSeconds giây", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
          }
          Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerButton("Phát ngay", onNextEpisode, Modifier.focusRequester(primaryFocus), Icons.Filled.PlayArrow, focusScale = 1.08f)
            if (countdownSeconds != null) PlayerButton("Hủy", onCancelCountdown)
          }
        }
      }
    }
  }
  LaunchedEffect(Unit) { primaryFocus.requestFocusIfAttached() }
}

/** Bottom-right prompt over an episode's closing seconds; it sits above the control bar so the two never overlap. */
@Composable
fun NextEpisodeCard(
  episodeTitle: String?,
  countdownSeconds: Int,
  totalSeconds: Int,
  onPlayNow: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val playFocus = remember { FocusRequester() }
  Column(modifier.width(300.dp).background(DialogColor, RoundedCornerShape(14.dp)).padding(18.dp)) {
    Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      CountdownRing(countdownSeconds, totalSeconds)
      Column {
        Text("TẬP TIẾP THEO", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(episodeTitle.orEmpty(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      PlayerButton("Phát ngay ($countdownSeconds)", onPlayNow, Modifier.focusRequester(playFocus), Icons.Filled.PlayArrow)
      PlayerButton("Hủy", onCancel)
    }
  }
  LaunchedEffect(Unit) { playFocus.requestFocusIfAttached() }
}

/** A brief centre icon confirming a play/pause toggle. Autoplay starting is not a toggle, so the first state shows nothing. */
@Composable
fun PlayPauseFlash(isPlaying: Boolean) {
  val alpha = remember { Animatable(0f) }
  val scale = remember { Animatable(0.8f) }
  var first by remember { mutableStateOf(true) }
  LaunchedEffect(isPlaying) {
    if (first) {
      first = false
      return@LaunchedEffect
    }
    launch {
      alpha.animateTo(1f, tween(80))
      alpha.animateTo(0f, tween(450))
    }
    scale.snapTo(0.8f)
    scale.animateTo(1.2f, tween(530))
  }
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Box(
      Modifier.size(112.dp).graphicsLayer { this.alpha = alpha.value; scaleX = scale.value; scaleY = scale.value }.background(Color.Black.copy(alpha = 0.6f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(if (isPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(52.dp))
    }
  }
}

/** Polls the player directly: the 250 ms progress tick would show a line up to half a second late. */
private const val CUE_POLL_MS = 100L
private const val PREVIEW_TEXT = "Phụ đề mẫu — Xem thử cỡ chữ và màu sắc"

/**
 * Subtitles drawn as text over the video rather than handed to ExoPlayer: VSMov's
 * files mix WebVTT and SubRip timestamps under one extension, and text renders sharp
 * at any TV resolution.
 */
@Composable
fun SubtitleOverlay(cues: List<SubtitleCue>, positionSeconds: () -> Double, style: SubtitleStyle, raised: Boolean, preview: Boolean) {
  var cueText by remember { mutableStateOf("") }
  LaunchedEffect(cues) {
    while (true) {
      cueText = cueTextAt(cues, positionSeconds())
      delay(CUE_POLL_MS)
    }
  }
  val text = cueText.ifEmpty { if (preview) PREVIEW_TEXT else "" }
  if (text.isEmpty()) return
  val bottom = if (raised) maxOf(style.position.value, SUBTITLE_BOTTOM_WITH_CONTROLS) else style.position.value
  Box(Modifier.fillMaxSize().padding(start = 96.dp, end = 96.dp, bottom = bottom.dp), contentAlignment = Alignment.BottomCenter) {
    Text(
      text,
      textAlign = TextAlign.Center,
      style = TextStyle(
        fontFamily = style.font.value,
        fontWeight = FontWeight.SemiBold,
        color = style.color.value,
        fontSize = style.size.value.sp,
        lineHeight = (style.size.value * 1.3f).toInt().sp,
        shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, 2f), blurRadius = 6f),
      ),
    )
  }
}

/** Right-edge sheet. Focus stays inside it while open; the controls behind stay focusable so a closing panel can hand focus back. */
@Composable
fun SidePanel(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  Column(modifier.fillMaxHeight().width(384.dp).background(PanelBackground)) {
    Box(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 40.dp, bottom = 20.dp)) {
      Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
    Box(Modifier.weight(1f).focusGroup().focusProperties { onExit = { cancelFocusChange() } }) { content() }
  }
}

val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

fun speedLabel(speed: Float): String = if (speed == 1f) "1" else speed.toString().removeSuffix(".0")

@Composable
fun SpeedPanel(currentSpeed: Float, onSelect: (Float) -> Unit) {
  val selectedFocus = remember { FocusRequester() }
  SidePanel("Tốc độ phát") {
    Column {
      PLAYBACK_SPEEDS.forEach { speed ->
        PanelRow(
          label = if (speed == 1f) "1× (Bình thường)" else "${speedLabel(speed)}×",
          isSelected = speed == currentSpeed,
          onClick = { onSelect(speed) },
          modifier = if (speed == currentSpeed) Modifier.focusRequester(selectedFocus) else Modifier,
        )
      }
    }
  }
  LaunchedEffect(Unit) { selectedFocus.requestFocusIfAttached() }
}

@Composable
fun EpisodesPanel(episodes: List<Episode>, currentEpisodeSlug: String, onSelect: (Episode) -> Unit) {
  // Long series have hundreds of episodes; open on the current one.
  val currentIndex = episodes.indexOfFirst { it.slug == currentEpisodeSlug }.coerceAtLeast(0)
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex)
  val currentFocus = remember { FocusRequester() }
  SidePanel("Danh sách tập") {
    LazyColumn(state = listState) {
      itemsIndexed(episodes, key = { index, episode -> "${episode.slug}:$index" }) { index, episode ->
        PanelRow(
          label = episode.name,
          isSelected = episode.slug == currentEpisodeSlug,
          onClick = { onSelect(episode) },
          modifier = if (index == currentIndex) Modifier.focusRequester(currentFocus) else Modifier,
        )
      }
    }
  }
  LaunchedEffect(Unit) { currentFocus.requestFocusIfAttached() }
}

@Composable
fun SubtitlePanel(
  tracks: List<SubtitleTrack>,
  selectedTrack: SubtitleTrack?,
  style: SubtitleStyle,
  onSelectTrack: (SubtitleTrack?) -> Unit,
  onStyleChange: (fontId: String?, colorId: String?, sizeId: String?, positionId: String?) -> Unit,
) {
  val selectedFocus = remember { FocusRequester() }
  SidePanel("Phụ đề") {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      PanelRow("Tắt", selectedTrack == null, { onSelectTrack(null) }, if (selectedTrack == null) Modifier.focusRequester(selectedFocus) else Modifier)
      tracks.forEach { track ->
        val isSelected = track.url == selectedTrack?.url
        PanelRow(track.label, isSelected, { onSelectTrack(track) }, if (isSelected) Modifier.focusRequester(selectedFocus) else Modifier)
      }
      Text("Tuỳ chỉnh", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp, modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 20.dp, bottom = 8.dp))
      PanelRow("Phông chữ: ${style.font.label}", false, { onStyleChange(SUBTITLE_FONTS.nextId(style.font), null, null, null) })
      PanelRow("Màu chữ: ${style.color.label}", false, { onStyleChange(null, SUBTITLE_COLORS.nextId(style.color), null, null) })
      PanelRow("Cỡ chữ: ${style.size.label}", false, { onStyleChange(null, null, SUBTITLE_SIZES.nextId(style.size), null) })
      PanelRow("Vị trí: ${style.position.label}", false, { onStyleChange(null, null, null, SUBTITLE_POSITIONS.nextId(style.position)) })
    }
  }
  LaunchedEffect(Unit) { selectedFocus.requestFocusIfAttached() }
}

private val DialogColor = Color(0xFF18181B).copy(alpha = 0.96f)

/** The seconds left inside a ring that empties as they run out. */
@Composable
private fun CountdownRing(seconds: Int, total: Int) {
  val fraction = if (total <= 0) 0f else (seconds.toFloat() / total).coerceIn(0f, 1f)
  Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
      val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
      drawArc(Color.White.copy(alpha = 0.15f), 0f, 360f, useCenter = false, style = stroke)
      drawArc(Accent, -90f, 360f * fraction, useCenter = false, style = stroke)
    }
    Text(seconds.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
  }
}
