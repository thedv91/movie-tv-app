package com.movieapp.tv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.movieapp.tv.ui.components.ButtonVariant
import com.movieapp.tv.ui.components.TvButton
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Field
import com.movieapp.tv.ui.theme.Foreground
import com.movieapp.tv.ui.theme.Muted
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface

private val ROWS = listOf(
  listOf("A", "B", "C", "D", "E", "F", "G", "H", "I"),
  listOf("J", "K", "L", "M", "N", "O", "P", "Q", "R"),
  listOf("S", "T", "U", "V", "W", "X", "Y", "Z", "0"),
  listOf("1", "2", "3", "4", "5", "6", "7", "8", "9"),
  listOf("SPC", "DEL", "SEARCH"),
)

/**
 * On-screen keyboard showing every letter and digit at once, with explicit D-pad routes for
 * every key, so the short action row never leaves a dead zone. Left wraps inside a row; Right on the last key is left
 * open so focus can move on to the results. Up and Down wrap top to bottom, with the
 * mic as the row above the first.
 */
@Composable
fun TvKeyboard(
  query: String,
  onKeyPress: (String) -> Unit,
  onBackspace: () -> Unit,
  onSearch: () -> Unit,
  onVoice: (() -> Unit)?,
  isListening: Boolean,
  firstKeyFocus: FocusRequester,
  modifier: Modifier = Modifier,
) {
  val keys = remember { ROWS.mapIndexed { r, row -> row.mapIndexed { c, _ -> if (r == 0 && c == 0) null else FocusRequester() } } }
  fun requester(row: Int, col: Int): FocusRequester = keys[row][col] ?: firstKeyFocus
  val mic = remember { FocusRequester() }
  val lastRow = ROWS.lastIndex

  Column(modifier.padding(bottom = 16.dp)) {
    Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
      Box(
        Modifier.weight(1f).height(38.dp).background(Field, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        Text(
          query.ifEmpty { if (isListening) "Đang nghe..." else "Nhập tên phim..." },
          fontSize = 15.sp,
          letterSpacing = 1.sp,
          color = if (query.isEmpty()) Muted else Color.White,
        )
      }
      if (onVoice != null) {
        TvButton(
          onClick = onVoice,
          icon = if (isListening) Icons.Filled.Mic else Icons.Outlined.MicNone,
          contentDescription = "Tìm kiếm bằng giọng nói",
          variant = if (isListening) ButtonVariant.PRIMARY else ButtonVariant.OUTLINE,
          minWidth = 44.dp,
          modifier = Modifier.focusRequester(mic).focusProperties {
            down = requester(0, 0)
            up = requester(lastRow, 0)
          },
        )
      }
    }
    ROWS.forEachIndexed { r, row ->
      Row(Modifier.padding(bottom = KEY_GAP), horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
        row.forEachIndexed { c, key ->
          val lastCol = row.lastIndex
          val upRow = if (r > 0) r - 1 else lastRow
          val downRow = if (r < lastRow) r + 1 else 0
          KeyboardKey(
            onClick = {
              when (key) {
                "DEL" -> onBackspace()
                "SPC" -> onKeyPress(" ")
                "SEARCH" -> onSearch()
                else -> onKeyPress(key)
              }
            },
            label = when (key) {
              "SPC" -> "Dấu cách"
              "DEL" -> "Xóa"
              else -> key
            },
            isSearch = key == "SEARCH",
            // The action row spans the nine columns: space and delete two columns' worth each, search the rest.
            modifier = Modifier.weight(if (key.length == 1) 1f else if (key == "SEARCH") 5f else 2f).focusRequester(requester(r, c)).focusProperties {
              left = requester(r, if (c > 0) c - 1 else lastCol)
              if (c < lastCol) right = requester(r, c + 1)
              up = if (r == 0 && onVoice != null) mic else requester(upRow, minOf(c, ROWS[upRow].lastIndex))
              down = if (r == lastRow && onVoice != null) mic else requester(downRow, minOf(c, ROWS[downRow].lastIndex))
            },
          )
        }
      }
    }
  }
}

private val KEY_HEIGHT = 32.dp
private val KEY_GAP = 5.dp
private val KeyShape = RoundedCornerShape(6.dp)
private val KeyColor = Color(0xFF1C1C20)

@Composable
private fun KeyboardKey(onClick: () -> Unit, label: String, isSearch: Boolean, modifier: Modifier) {
  Surface(
    onClick = onClick,
    modifier = modifier.height(KEY_HEIGHT),
    shape = ClickableSurfaceDefaults.shape(KeyShape),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = if (isSearch) Accent.copy(alpha = 0.16f) else KeyColor,
      contentColor = if (isSearch) Accent else Color(0xFFE4E4E7),
      focusedContainerColor = Foreground,
      focusedContentColor = AccentForeground,
    ),
    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Accent), shape = KeyShape)),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
  ) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      if (isSearch) Icon(Icons.Outlined.Search, contentDescription = "Tìm kiếm", modifier = Modifier.size(16.dp))
      else Text(label, fontSize = if (label.length == 1) 13.sp else 11.sp, fontWeight = FontWeight.SemiBold)
    }
  }
}
