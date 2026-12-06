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
import com.movieapp.tv.ui.profile.ProfileScreen
import com.movieapp.tv.ui.search.SearchScreen

/** Screen changes are instant, as in the React Native build; an animation would only delay the first frame. */
@Composable
fun AppNavigation(backStack: NavBackStack<NavKey>) {
  val noAnimation = EnterTransition.None togetherWith ExitTransition.None
  NavDisplay(
    backStack = backStack,
    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
    transitionSpec = { noAnimation },
    popTransitionSpec = { noAnimation },
    predictivePopTransitionSpec = { noAnimation },
    entryProvider = entryProvider {
      entry<HomeRoute> { HomeScreen(navigate = backStack::add) }
      entry<SearchRoute> { SearchScreen(navigate = backStack::add) }
      entry<ProfileRoute> {
        ProfileScreen(onProfileChosen = {
          backStack.clear()
          backStack.add(HomeRoute)
        })
      }
      entry<FilterRoute> { FilterScreen(navigate = backStack::add) }
      entry<ListRoute> { route -> ListScreen(route.type, navigate = backStack::add) }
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
