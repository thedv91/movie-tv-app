package com.movieapp.tv.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.movieapp.tv.ui.theme.Accent

fun formatTime(seconds: Double): String {
  val total = seconds.toLong().coerceAtLeast(0)
  val h = total / 3600
  val m = (total % 3600) / 60
  val s = total % 60
  return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** A rounded text button for the player's dialogs and overlays. */
@Composable
fun PlayerButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  focusScale: Float = 1.05f,
) {
  var focused by remember { mutableStateOf(false) }
  val shape = RoundedCornerShape(8.dp)
  Surface(
    onClick = onClick,
    modifier = modifier.onFocusChanged { focused = it.isFocused },
    shape = ClickableSurfaceDefaults.shape(shape),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = Color.White.copy(alpha = 0.08f),
      focusedContainerColor = Color.White.copy(alpha = 0.2f),
      contentColor = Color.White,
      focusedContentColor = Color.White,
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = focusScale),
    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape)),
  ) {
    Row(
      Modifier.padding(horizontal = 20.dp, vertical = 10.dp).align(Alignment.Center),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
      Text(text, color = Color.White, fontSize = 16.sp, fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium)
    }
  }
}

/** A round icon button of the control bar; its label shows under it only while focused, without shifting the row. */
@Composable
fun ControlIconButton(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var focused by remember { mutableStateOf(false) }
  val scale by animateFloatAsState(if (focused) 1.15f else 1f, tween(120), label = "icon-scale")
  Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Surface(
      onClick = onClick,
      modifier = modifier.size(56.dp).graphicsLayer { scaleX = scale; scaleY = scale }.onFocusChanged { focused = it.isFocused },
      shape = ClickableSurfaceDefaults.shape(CircleShape),
      colors = ClickableSurfaceDefaults.colors(
        containerColor = Color.White.copy(alpha = 0.1f),
        focusedContainerColor = Color.White,
        contentColor = Color.White,
        focusedContentColor = Color.Black,
      ),
      scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
      Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp).align(Alignment.Center), tint = if (focused) Color.Black else Color.White)
    }
    Text(
      label,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      color = Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 8.dp).graphicsLayer { alpha = if (focused) 1f else 0f },
    )
  }
}

const val PANEL_ROW_HEIGHT = 56

/** One choice in a side panel: a check marks the current choice, focus inverts the row. */
@Composable
fun PanelRow(label: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  var focused by remember { mutableStateOf(false) }
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().height(PANEL_ROW_HEIGHT.dp).onFocusChanged { focused = it.isFocused },
    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(0.dp)),
    colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.White),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
  ) {
    Row(Modifier.padding(horizontal = 32.dp).align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.width(20.dp)) {
        if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = if (focused) Color.Black else Accent, modifier = Modifier.size(20.dp))
      }
      Text(
        label,
        fontSize = 16.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontWeight = if (focused || isSelected) FontWeight.SemiBold else FontWeight.Normal,
        color = when {
          focused -> Color.Black
          isSelected -> Color.White
          else -> Color.White.copy(alpha = 0.8f)
        },
      )
    }
  }
}

@Composable
fun Spinner(modifier: Modifier = Modifier, size: Dp = 36.dp) {
  val rotation by rememberInfiniteTransition(label = "spinner").animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
    label = "spinner-rotation",
  )
  Canvas(modifier.size(size).graphicsLayer { rotationZ = rotation }) {
    drawArc(Accent, startAngle = 0f, sweepAngle = 270f, useCenter = false, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
  }
}
