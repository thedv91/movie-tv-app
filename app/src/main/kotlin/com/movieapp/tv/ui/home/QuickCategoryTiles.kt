package com.movieapp.tv.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.movieapp.tv.ui.common.trapHorizontalFocus
import com.movieapp.tv.ui.components.RowHeading
import com.movieapp.tv.ui.theme.Surface as SurfaceColor

private data class QuickTile(val label: String, val slug: String, val icon: ImageVector, val tint: Color)

private val TILES = listOf(
  QuickTile("Phim lẻ", "phim-le", Icons.Outlined.Movie, Color(0xFFF59E0B)),
  QuickTile("Phim bộ", "phim-bo", Icons.Outlined.PhotoLibrary, Color(0xFF0EA5E9)),
  QuickTile("Hoạt hình", "hoat-hinh", Icons.Outlined.SentimentSatisfied, Color(0xFF8B5CF6)),
  QuickTile("TV Shows", "tv-shows", Icons.Outlined.Tv, Color(0xFF10B981)),
  QuickTile("Vietsub", "phim-vietsub", Icons.Outlined.ChatBubbleOutline, Color(0xFFF43F5E)),
)

private val TileShape = RoundedCornerShape(16.dp)

@Composable
fun QuickCategoryTiles(onSelectCategory: (String) -> Unit, modifier: Modifier = Modifier) {
  Column(modifier.padding(bottom = 32.dp)) {
    RowHeading("Bạn đang muốn xem gì?")
    Row(
      Modifier.padding(16.dp).trapHorizontalFocus().focusRestorer(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      TILES.forEach { tile ->
        Surface(
          onClick = { onSelectCategory(tile.slug) },
          modifier = Modifier.weight(1f).height(80.dp),
          shape = ClickableSurfaceDefaults.shape(TileShape),
          colors = ClickableSurfaceDefaults.colors(containerColor = SurfaceColor, focusedContainerColor = SurfaceColor),
          scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
          border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = TileShape)),
        ) {
          Box(
            Modifier.fillMaxSize().background(Brush.linearGradient(listOf(tile.tint.copy(alpha = 0.38f), tile.tint.copy(alpha = 0.12f)))),
            contentAlignment = Alignment.CenterStart,
          ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
              Text(tile.label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
          }
        }
      }
    }
  }
}
