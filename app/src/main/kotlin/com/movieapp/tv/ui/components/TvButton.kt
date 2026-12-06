package com.movieapp.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.DefaultFill

enum class ButtonVariant { PRIMARY, SECONDARY, TERTIARY, OUTLINE }

private val FocusBorder = Border(BorderStroke(2.dp, Color.White), shape = CircleShape)

/** A pill button. Focus draws a white ring; the fill comes from the variant. */
@Composable
fun TvButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  label: String? = null,
  icon: ImageVector? = null,
  contentDescription: String? = label,
  variant: ButtonVariant = ButtonVariant.TERTIARY,
  minWidth: Dp = 0.dp,
  horizontalPadding: Dp = if (label == null) 12.dp else 16.dp,
) {
  val container = when (variant) {
    ButtonVariant.PRIMARY -> Accent
    ButtonVariant.SECONDARY -> DefaultFill
    ButtonVariant.TERTIARY -> Color.White.copy(alpha = 0.1f)
    ButtonVariant.OUTLINE -> Color.Transparent
  }
  val content = if (variant == ButtonVariant.PRIMARY) AccentForeground else Color.White
  val restingBorder = if (variant == ButtonVariant.OUTLINE) Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)), shape = CircleShape) else Border.None
  Surface(
    onClick = onClick,
    modifier = modifier.defaultMinSize(minWidth = minWidth, minHeight = 40.dp),
    shape = ClickableSurfaceDefaults.shape(CircleShape),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = container,
      contentColor = content,
      focusedContainerColor = container,
      focusedContentColor = content,
      pressedContainerColor = container,
      pressedContentColor = content,
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    border = ClickableSurfaceDefaults.border(border = restingBorder, focusedBorder = FocusBorder),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 10.dp).align(Alignment.Center),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) Icon(icon, contentDescription = if (label == null) contentDescription else null, modifier = Modifier.size(18.dp), tint = content)
      if (label != null) Text(label, color = content, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
  }
}
