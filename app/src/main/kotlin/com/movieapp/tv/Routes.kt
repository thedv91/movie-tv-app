package com.movieapp.tv

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute : NavKey

@Serializable data object SearchRoute : NavKey

@Serializable data object FilterRoute : NavKey

@Serializable data object TopRoute : NavKey

@Serializable data class ListRoute(val type: String) : NavKey

/** [source] is set only when the page must open on one source, such as a Continue Watching title. */
@Serializable data class DetailRoute(val slug: String, val source: String? = null) : NavKey

@Serializable
data class PlayerRoute(
  val slug: String,
  val episodeSlug: String,
  val serverName: String,
  val startPosition: Double = 0.0,
  val source: String? = null,
  /** Starts at 0 without the resume question, even when a position is saved. */
  val fromStart: Boolean = false,
) : NavKey
