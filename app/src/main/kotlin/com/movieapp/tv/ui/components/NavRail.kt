package com.movieapp.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.movieapp.tv.FilterRoute
import com.movieapp.tv.HomeRoute
import com.movieapp.tv.ListRoute
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.SearchRoute
import com.movieapp.tv.TopRoute
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Background
import com.movieapp.tv.ui.theme.Foreground
import com.movieapp.tv.ui.theme.Muted

/** The rail's resting width; top-level content starts after it and keeps its width while the rail is open. */
val RailCollapsedWidth = 60.dp
private val RailExpandedWidth = 210.dp
private val RailItemShape = RoundedCornerShape(12.dp)
private val RailOpenColor = Color(0xFF111114)

/** The screens the rail switches between. A list destination is one catalogue slug. */
enum class TopLevelDestination(val label: String, val icon: ImageVector, val route: NavKey) {
  SEARCH("Tìm kiếm", Icons.Outlined.Search, SearchRoute),
  HOME("Trang chủ", Icons.Outlined.Home, HomeRoute),
  TOP("Xem nhiều", Icons.Outlined.Whatshot, TopRoute),
  MOVIES("Phim lẻ", Icons.Outlined.Movie, ListRoute("phim-le")),
  SERIES("Phim bộ", Icons.Outlined.PhotoLibrary, ListRoute("phim-bo")),
  ANIMATION("Hoạt hình", Icons.Outlined.SentimentSatisfied, ListRoute("hoat-hinh")),
  TV_SHOWS("TV Shows", Icons.Outlined.Tv, ListRoute("tv-shows")),
  FILTER("Bộ lọc", Icons.Outlined.Tune, FilterRoute);

  companion object {
    fun of(route: NavKey): TopLevelDestination? = entries.firstOrNull { it.route == route }
  }
}

/** Lets a screen send focus to the rail and ask whether the rail holds it; Home's Back key needs both. */
@Stable
class RailState internal constructor(internal val currentItem: FocusRequester, internal val content: FocusRequester) {
  var hasFocus by mutableStateOf(false)
    internal set

  /**
   * True once the viewer has pressed a key inside the rail, until focus leaves it. A screen that
   * takes its first focus late (rows still loading) checks this rather than [hasFocus]: while
   * nothing in the content can take focus, the window parks its initial focus on the rail, and
   * that focus is not the viewer's choice.
   */
  var isInUse by mutableStateOf(false)
    internal set

  fun focus() = currentItem.requestFocusIfAttached()
}

/**
 * A top-level screen beside the navigation rail. Focus that comes back from the rail
 * lands on the item the viewer left.
 */
@Composable
fun TopLevelScaffold(
  destination: TopLevelDestination,
  onNavigate: (NavKey) -> Unit,
  content: @Composable (RailState) -> Unit,
) {
  val rail = remember { RailState(FocusRequester(), FocusRequester()) }
  Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().padding(start = RailCollapsedWidth).focusRequester(rail.content).focusRestorer()) { content(rail) }
    NavRail(destination, rail, onNavigate)
  }
}

/**
 * Icons only while focus is elsewhere; labels appear while the rail holds focus, over a
 * scrim on the content. Entering the rail lands on the current screen's item. The last
 * item cycles the lead source.
 */
@Composable
private fun NavRail(current: TopLevelDestination, rail: RailState, onNavigate: (NavKey) -> Unit) {
  val session = LocalAppContainer.current.session
  val source by session.preferredSource.collectAsState()
  val expanded = rail.hasFocus
  if (expanded) {
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Background.copy(alpha = 0.92f), Background.copy(alpha = 0.6f), Color.Transparent))))
  }
  Column(
    Modifier
      .fillMaxHeight()
      .width(if (expanded) RailExpandedWidth else RailCollapsedWidth)
      .then(
        if (expanded) Modifier.background(RailOpenColor)
        else Modifier.background(Brush.horizontalGradient(listOf(Background.copy(alpha = 0.85f), Color.Transparent))),
      )
      .onFocusChanged {
        rail.hasFocus = it.hasFocus
        if (!it.hasFocus) rail.isInUse = false
      }
      // Entering from the content counts too: Left's key-up arrives after focus has moved here.
      .onPreviewKeyEvent {
        rail.isInUse = true
        false
      }
      .focusProperties {
        onEnter = { rail.currentItem.requestFocus() }
        // A geometric search would pick whatever card sits level with the rail item.
        onExit = { if (requestedFocusDirection == FocusDirection.Right) rail.content.requestFocus() }
      }
      .focusGroup()
      .padding(horizontal = 8.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(Modifier.padding(start = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(Modifier.size(32.dp).background(Accent, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = AccentForeground, modifier = Modifier.size(22.dp))
      }
      if (expanded) Text("Phim", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
    TopLevelDestination.entries.forEach { destination ->
      val isCurrent = destination == current
      RailItem(
        label = destination.label,
        icon = destination.icon,
        isCurrent = isCurrent,
        expanded = expanded,
        onClick = { onNavigate(destination.route) },
        modifier = if (isCurrent) Modifier.focusRequester(rail.currentItem) else Modifier,
      )
    }
    Spacer(Modifier.weight(1f))
    RailItem(
      label = "Nguồn · ${source.label}",
      icon = Icons.Outlined.Dns,
      isCurrent = false,
      expanded = expanded,
      onClick = { session.setPreferredSource(nextSource(source)) },
    )
  }
}

private fun nextSource(current: SourceId): SourceId {
  val enabled = SourceId.entries.filter { it.enabled }
  return enabled[(enabled.indexOf(current) + 1) % enabled.size]
}

@Composable
private fun RailItem(
  label: String,
  icon: ImageVector,
  isCurrent: Boolean,
  expanded: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val restingContent = if (isCurrent) Accent else Muted
  val restingContainer = if (isCurrent && expanded) Accent.copy(alpha = 0.14f) else Color.Transparent
  Surface(
    onClick = onClick,
    modifier = modifier.height(44.dp).then(if (expanded) Modifier.fillMaxWidth() else Modifier.width(44.dp)),
    shape = ClickableSurfaceDefaults.shape(RailItemShape),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = restingContainer,
      contentColor = restingContent,
      focusedContainerColor = Foreground,
      focusedContentColor = AccentForeground,
      pressedContainerColor = Foreground,
      pressedContentColor = AccentForeground,
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
  ) {
    Row(
      Modifier.fillMaxHeight().padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
      if (expanded) Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
  }
}
