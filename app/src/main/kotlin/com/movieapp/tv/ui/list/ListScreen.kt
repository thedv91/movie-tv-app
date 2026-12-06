package com.movieapp.tv.ui.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.components.MovieGrid
import androidx.tv.material3.Text

@Composable
fun ListScreen(type: String, navigate: (NavKey) -> Unit) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()
  val query = rememberQuery(container.movies.list(type, lead))
  // VSMov answers with an empty title; fall back to the slug rather than a blank heading.
  val title = query.data?.title?.ifEmpty { null } ?: type
  Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp))
    MovieGrid(
      items = query.data?.items.orEmpty(),
      isLoading = query.isLoading,
      isError = query.isError,
      onRetry = query.retry,
      actions = rememberCardActions(navigate),
      focusMemory = rememberFocusMemory(),
    )
  }
}
