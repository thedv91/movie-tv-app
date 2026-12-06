package com.movieapp.tv.ui.filter

import com.movieapp.tv.ui.common.requestFocusIfAttached
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.LocalContentColor
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.AccentText
import com.movieapp.tv.ui.theme.Surface as SurfaceColor
import com.movieapp.tv.ui.theme.Foreground

data class FilterOption(val label: String, val value: String)

private val ChipShape = RoundedCornerShape(10.dp)
private val Neutral800 = Color(0xFF262626)
private val Neutral700 = Color(0xFF404040)
private val Neutral600 = Color(0xFF525252)
private val OPTION_LIST_MIN_WIDTH = 200.dp

/**
 * A chip naming the filter and its chosen option; pressing it opens the options below it, and
 * Back closes them. A choice other than [defaultValue] tints the chip, so the active filters
 * read at a glance.
 */
@Composable
fun FilterSelect(
  title: String,
  value: String,
  options: List<FilterOption>,
  onChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  defaultValue: String = "",
) {
  var open by remember { mutableStateOf(false) }
  var pillHeight by remember { mutableStateOf(0) }
  var pillWidth by remember { mutableStateOf(0) }
  val selected = options.firstOrNull { it.value == value } ?: options.firstOrNull()

  // Judged on what the chip shows: a value missing from this source's options shows the first option.
  val active = (selected?.value ?: defaultValue) != defaultValue
  Column(modifier) {
    Box {
      Surface(
        onClick = { open = !open },
        modifier = Modifier.onSizeChanged { pillHeight = it.height; pillWidth = it.width },
        shape = ClickableSurfaceDefaults.shape(ChipShape),
        colors = ClickableSurfaceDefaults.colors(
          containerColor = if (active) Accent.copy(alpha = 0.16f) else SurfaceColor,
          contentColor = if (active) AccentText else Color(0xFFE4E4E7),
          focusedContainerColor = Foreground,
          focusedContentColor = AccentForeground,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
      ) {
        Row(
          Modifier.widthIn(min = 120.dp).padding(horizontal = 12.dp, vertical = 7.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(title, color = LocalContentColor.current.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
          Text(selected?.label.orEmpty(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
          Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
        }
      }
      if (open) {
        Popup(
          offset = IntOffset(0, pillHeight),
          onDismissRequest = { open = false },
          properties = PopupProperties(focusable = true),
        ) {
          OptionList(
            options = options,
            value = value,
            selectedValue = selected?.value,
            width = with(LocalDensity.current) { pillWidth.toDp() },
            onPick = {
              onChange(it)
              open = false
            },
          )
        }
      }
    }
  }
}

@Composable
private fun OptionList(options: List<FilterOption>, value: String, selectedValue: String?, width: androidx.compose.ui.unit.Dp, onPick: (String) -> Unit) {
  val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
  val selectedFocus = remember { FocusRequester() }
  LazyColumn(
    state = listState,
    modifier = Modifier
      .width(maxOf(width, OPTION_LIST_MIN_WIDTH))
      .heightIn(max = 320.dp)
      .background(Neutral800, RoundedCornerShape(8.dp))
      .border(BorderStroke(1.dp, Neutral700), RoundedCornerShape(8.dp)),
  ) {
    itemsIndexed(options, key = { _, option -> option.value }) { index, option ->
      Surface(
        onClick = { onPick(option.value) },
        modifier = Modifier.fillMaxWidth().then(if (index == selectedIndex) Modifier.focusRequester(selectedFocus) else Modifier),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(0.dp)),
        colors = ClickableSurfaceDefaults.colors(
          containerColor = if (option.value == value) Neutral600 else Neutral800,
          focusedContainerColor = Neutral600,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
      ) {
        Text(option.label, color = Color(0xFFD1D5DB), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
      }
    }
  }
  LaunchedEffect(Unit) { selectedFocus.requestFocusIfAttached() }
}
