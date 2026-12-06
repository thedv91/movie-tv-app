package com.movieapp.tv.ui.list

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.movieapp.tv.ListRoute
import com.movieapp.tv.ui.browse.BrowseFocus
import com.movieapp.tv.ui.browse.BrowseScreen
import com.movieapp.tv.ui.components.RailState
import com.movieapp.tv.ui.components.TopLevelDestination

/** [rail] is set when the list is a top-level screen beside the navigation rail. */
@Composable
fun ListScreen(type: String, navigate: (NavKey) -> Unit, rail: RailState? = null) {
  // VSMov answers with an empty title; the rail's label, then the slug, stand in rather than a blank heading.
  val title = TopLevelDestination.of(ListRoute(type))?.label ?: type
  BrowseScreen(slug = type, title = title, navigate = navigate, firstFocus = BrowseFocus.GRID, titleFromSource = true, rail = rail)
}
