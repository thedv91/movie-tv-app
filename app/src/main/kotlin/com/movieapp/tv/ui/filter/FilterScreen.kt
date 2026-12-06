package com.movieapp.tv.ui.filter

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.movieapp.tv.ui.browse.BrowseFocus
import com.movieapp.tv.ui.browse.BrowseScreen

private const val FILTER_LIST_SLUG = "phim-moi-cap-nhat"

/** Every newly updated title, narrowed by the chips. The category chip holds the first focus, as in the React Native build. */
@Composable
fun FilterScreen(navigate: (NavKey) -> Unit) {
  BrowseScreen(slug = FILTER_LIST_SLUG, title = "Bộ lọc", navigate = navigate, firstFocus = BrowseFocus.FILTERS, titleFromSource = false)
}
