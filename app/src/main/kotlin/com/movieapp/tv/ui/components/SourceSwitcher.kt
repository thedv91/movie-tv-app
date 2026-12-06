package com.movieapp.tv.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.domain.SourceId

/** One button per movie source; the viewer's preferred source is filled. Lay it out inside a Row. */
@Composable
fun SourceSwitcher() {
  val session = LocalAppContainer.current.session
  val preferred by session.preferredSource.collectAsState()
  SourceId.entries.filter { it.enabled }.forEach { source ->
    val selected = source == preferred
    TvButton(
      onClick = { session.setPreferredSource(source) },
      label = source.label,
      icon = if (selected) Icons.Filled.Dns else Icons.Outlined.Dns,
      contentDescription = "Nguồn phim ${source.label}",
      variant = if (selected) ButtonVariant.PRIMARY else ButtonVariant.TERTIARY,
    )
  }
}
