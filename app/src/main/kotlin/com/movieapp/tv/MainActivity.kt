package com.movieapp.tv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.movieapp.tv.ui.theme.MovieAppTheme

class MainActivity : ComponentActivity() {
  /** A link that arrived while the app was running; singleTask delivers it to onNewIntent. */
  private val pendingLink = mutableStateOf<NavKey?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    // The launch theme draws the splash as the window background; swap it before the first frame.
    setTheme(R.style.AppTheme)
    super.onCreate(savedInstanceState)
    val container = (application as MovieApp).container
    val start: NavKey = routeFor(intent) ?: HomeRoute
    setContent {
      CompositionLocalProvider(LocalAppContainer provides container) {
        MovieAppTheme {
          val backStack = rememberNavBackStack(*listOfNotNull(HomeRoute, start.takeIf { it != HomeRoute }).toTypedArray())
          val link = pendingLink.value
          LaunchedEffect(link) {
            if (link != null) {
              backStack.add(link)
              pendingLink.value = null
            }
          }
          AppNavigation(backStack)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    pendingLink.value = routeFor(intent)
  }
}

/** `movieapp://profile` and `movieapp://search` open those screens on top of Home, as expo-router's links did. */
private fun routeFor(intent: Intent?): NavKey? = when (intent?.data?.host) {
  "profile" -> ProfileRoute
  "search" -> SearchRoute
  "filter" -> FilterRoute
  else -> null
}
