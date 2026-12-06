package com.movieapp.tv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.movieapp.tv.ui.components.SourceSwitcher
import com.movieapp.tv.ui.components.TvButton

/** Filter and search buttons plus the source switcher, floating over the hero on a dark fade. */
@Composable
fun HomeHeader(onFilter: () -> Unit, onSearch: () -> Unit, content: FocusRequester, modifier: Modifier = Modifier) {
  Box(
    modifier
      // The header floats over the top of the scrolling list, so a geometric search finds
      // nothing "below" it: the list's focus group starts above the buttons.
      .focusProperties { down = content }
      .fillMaxWidth()
      .background(Brush.verticalGradient(listOf(Color(0xEB141414), Color(0x59141414), Color.Transparent)))
      .padding(bottom = 32.dp),
  ) {
    Row(
      Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TvButton(onClick = onFilter, label = "Bộ Lọc", icon = Icons.Outlined.Tune)
      TvButton(onClick = onSearch, label = "Tìm Kiếm", icon = Icons.Outlined.Search)
      Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(28.dp).background(Color.White.copy(alpha = 0.2f)))
      SourceSwitcher()
    }
  }
}
