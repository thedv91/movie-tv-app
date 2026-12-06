package com.movieapp.tv

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.movieapp.tv.ui.detail.DetailScreen
import com.movieapp.tv.ui.filter.FilterScreen
import com.movieapp.tv.ui.home.HomeScreen
import com.movieapp.tv.ui.list.ListScreen
import com.movieapp.tv.ui.player.PlayerScreen
import com.movieapp.tv.ui.components.TopLevelDestination
import com.movieapp.tv.ui.components.TopLevelScaffold
import com.movieapp.tv.ui.search.SearchScreen
import com.movieapp.tv.ui.top.TopScreen

/** Screen changes are instant, as in the React Native build; an animation would only delay the first frame. */
@Composable
fun AppNavigation(backStack: NavBackStack<NavKey>) {
  val noAnimation = EnterTransition.None togetherWith ExitTransition.None
  // The rail swaps the top-level screen above Home instead of stacking one per press, so
  // Back from any top-level screen returns to Home.
  val switchTopLevel: (NavKey) -> Unit = { route ->
    if (backStack.last() != route) {
      while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
      if (route != HomeRoute) backStack.add(route)
    }
  }
  NavDisplay(
    backStack = backStack,
    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
    transitionSpec = { noAnimation },
    popTransitionSpec = { noAnimation },
    predictivePopTransitionSpec = { noAnimation },
    entryProvider = entryProvider {
      entry<HomeRoute> {
        TopLevelScaffold(TopLevelDestination.HOME, switchTopLevel) { rail -> HomeScreen(navigate = backStack::add, rail = rail) }
      }
      entry<SearchRoute> {
        TopLevelScaffold(TopLevelDestination.SEARCH, switchTopLevel) { SearchScreen(navigate = backStack::add) }
      }
      entry<TopRoute> {
        TopLevelScaffold(TopLevelDestination.TOP, switchTopLevel) { rail -> TopScreen(navigate = backStack::add, rail = rail) }
      }
      entry<FilterRoute> {
        TopLevelScaffold(TopLevelDestination.FILTER, switchTopLevel) { FilterScreen(navigate = backStack::add) }
      }
      entry<ListRoute> { route ->
        val destination = TopLevelDestination.of(route)
        if (destination == null) ListScreen(route.type, navigate = backStack::add)
        else TopLevelScaffold(destination, switchTopLevel) { rail -> ListScreen(route.type, navigate = backStack::add, rail = rail) }
      }
      entry<DetailRoute> { route ->
        DetailScreen(route, navigate = backStack::add, back = { backStack.removeAt(backStack.lastIndex) })
      }
      entry<PlayerRoute> { route ->
        PlayerScreen(
          route = route,
          back = { backStack.removeAt(backStack.lastIndex) },
          replace = { next -> backStack[backStack.lastIndex] = next },
        )
      }
    },
  )
}
