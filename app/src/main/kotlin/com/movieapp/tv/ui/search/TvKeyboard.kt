package com.movieapp.tv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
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
import com.movieapp.tv.ui.theme.Field
import com.movieapp.tv.ui.theme.Muted

private val ROWS = listOf(
  listOf("A", "B", "C", "D", "E", "F", "G", "H", "I"),
  listOf("J", "K", "L", "M", "N", "O", "P", "Q", "R"),
  listOf("S", "T", "U", "V", "W", "X", "Y", "Z", "0"),
  listOf("1", "2", "3", "4", "5", "6", "7", "8", "9"),
  listOf("SPC", "DEL", "SEARCH"),
)

/**
 * On-screen keyboard with explicit D-pad routes for every key, so the short action row
 * never leaves a dead zone. Left wraps inside a row; Right on the last key is left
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
    Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        Modifier.weight(1f).heightIn(min = 48.dp).background(Field, RoundedCornerShape(6.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        Text(
          query.ifEmpty { if (isListening) "Đang nghe..." else "Nhập tên phim..." },
          fontSize = 18.sp,
          letterSpacing = 1.sp,
          color = if (query.isEmpty()) Muted else androidx.compose.ui.graphics.Color.White,
        )
      }
      if (onVoice != null) {
        TvButton(
          onClick = onVoice,
          icon = if (isListening) Icons.Filled.Mic else Icons.Outlined.MicNone,
          contentDescription = "Tìm kiếm bằng giọng nói",
          variant = if (isListening) ButtonVariant.PRIMARY else ButtonVariant.OUTLINE,
          minWidth = 56.dp,
          modifier = Modifier.focusRequester(mic).focusProperties {
            down = requester(0, 0)
            up = requester(lastRow, 0)
          },
        )
      }
    }
    ROWS.forEachIndexed { r, row ->
      Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        row.forEachIndexed { c, key ->
          val lastCol = row.lastIndex
          val upRow = if (r > 0) r - 1 else lastRow
          val downRow = if (r < lastRow) r + 1 else 0
          TvButton(
            onClick = {
              when (key) {
                "DEL" -> onBackspace()
                "SPC" -> onKeyPress(" ")
                "SEARCH" -> onSearch()
                else -> onKeyPress(key)
              }
            },
            label = when (key) {
              "SPC" -> "␣"
              "DEL" -> "⌫"
              "SEARCH" -> null
              else -> key
            },
            icon = if (key == "SEARCH") Icons.Outlined.Search else null,
            contentDescription = if (key == "SEARCH") "Tìm kiếm" else null,
            variant = ButtonVariant.OUTLINE,
            minWidth = when (key) {
              "SEARCH" -> 100.dp
              "SPC", "DEL" -> 72.dp
              else -> 40.dp
            },
            // Nine character keys only fit the keyboard column with tight side padding.
            horizontalPadding = if (key.length == 1) 4.dp else 16.dp,
            modifier = Modifier.focusRequester(requester(r, c)).focusProperties {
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
