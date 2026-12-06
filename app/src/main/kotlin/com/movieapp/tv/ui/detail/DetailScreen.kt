package com.movieapp.tv.ui.detail

import com.movieapp.tv.ui.common.formatRating
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.DetailRoute
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.PlayerRoute
import com.movieapp.tv.data.image.BACKDROP_IMAGE_QUALITY
import com.movieapp.tv.data.image.BACKDROP_IMAGE_WIDTH
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.EpisodeServer
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieStatus
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.common.CenteredBringIntoViewSpec
import com.movieapp.tv.ui.common.MinimalBringIntoViewSpec
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.restorableFocus
import com.movieapp.tv.ui.common.trapHorizontalFocus
import com.movieapp.tv.ui.components.ButtonVariant
import com.movieapp.tv.ui.components.ContentRow
import com.movieapp.tv.ui.components.SkeletonRow
import com.movieapp.tv.ui.components.TvButton
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.Background
import com.movieapp.tv.ui.theme.Foreground
import com.movieapp.tv.ui.theme.Muted
import com.movieapp.tv.ui.theme.ShadeGrey
import com.movieapp.tv.ui.theme.Surface as SurfaceColor
import com.movieapp.tv.ui.theme.SurfaceSecondary
import com.movieapp.tv.ui.theme.Warning
import kotlinx.coroutines.launch

private const val RELATED_LIMIT = 15
private val TrailerPink = Color(0xFFEC4899)

@Composable
fun DetailScreen(route: DetailRoute, navigate: (NavKey) -> Unit, back: () -> Unit) {
  val container = LocalAppContainer.current
  val preferred by container.session.preferredSource.collectAsState()
  val lead = SourceId.fromId(route.source) ?: preferred
  val query = rememberQuery(container.movies.movie(route.slug, lead))
  val movie = query.data

  when {
    query.isLoading -> DetailSkeleton()
    movie == null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
      Text("Không tìm thấy phim", fontSize = 18.sp)
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TvButton(onClick = query.retry, label = "Thử lại")
        TvButton(onClick = back, label = "Quay lại")
      }
    }
    else -> MovieDetail(movie, navigate, back)
  }
}

@Composable
private fun MovieDetail(movie: Movie, navigate: (NavKey) -> Unit, back: () -> Unit) {
  var selectedServer by rememberSaveable { mutableIntStateOf(0) }
  var synopsisExpanded by rememberSaveable { mutableStateOf(false) }
  val server = movie.episodes?.getOrNull(selectedServer)
  val firstEpisode = server?.episodes?.firstOrNull()
  val canPlay = firstEpisode != null && movie.status != MovieStatus.TRAILER
  val focusMemory = rememberFocusMemory(initial = if (canPlay) "play" else "back")

  fun play(episode: Episode? = null, serverName: String? = null) {
    val target = episode ?: firstEpisode ?: return
    // Keeps the player on the source this page loaded from.
    navigate(PlayerRoute(movie.slug, target.slug, serverName ?: server?.serverName.orEmpty(), 0.0, movie.sourceId?.id))
  }

  val scrollState = rememberScrollState()
  val scope = rememberCoroutineScope()
  CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
  Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
    Box(
      Modifier
        .fillMaxWidth()
        .height(480.dp)
        // The banner holds the top-most focus targets, and bringing one into view would leave the
        // rest of the banner cut off, with no target left to move up to.
        .onFocusChanged { if (it.hasFocus) scope.launch { scrollState.animateScrollTo(0) } },
    ) {
      AsyncImage(
        model = sizedImageUrl(movie.posterUrl.ifEmpty { movie.thumbUrl }, BACKDROP_IMAGE_WIDTH, BACKDROP_IMAGE_QUALITY),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Column(
        Modifier.fillMaxSize()
          // Ends on the page colour, not pure black, so the banner has no visible bottom edge.
          .background(Brush.verticalGradient(0f to Color.Transparent, 0.5f to Background.copy(alpha = 0.6f), 1f to Background))
          .padding(start = 32.dp, end = 32.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.Bottom,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(movie.title, color = Color.White, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
          if (movie.status == MovieStatus.TRAILER) Text("Trailer", color = TrailerPink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        if (movie.originalTitle.isNotEmpty()) Text(movie.originalTitle, color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
        MetadataRow(movie)
        if (canPlay) {
          TvButton(
            onClick = { play() },
            label = if (movie.type == MovieType.SERIES) "Xem Tập 1" else "Xem Phim",
            icon = Icons.Filled.PlayArrow,
            variant = ButtonVariant.PRIMARY,
            modifier = Modifier.padding(top = 16.dp).restorableFocus(focusMemory, "play"),
          )
        }
      }
      TvButton(
        onClick = back,
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Quay lại",
        modifier = Modifier.align(Alignment.TopStart).padding(24.dp).restorableFocus(focusMemory, "back"),
      )
    }

    Column(Modifier.padding(horizontal = 32.dp)) {
      if (movie.genres.isNotEmpty()) GenreChips(movie)
      if (movie.synopsis.isNotEmpty()) {
        Surface(
          onClick = { synopsisExpanded = !synopsisExpanded },
          modifier = Modifier.padding(bottom = 16.dp).restorableFocus(focusMemory, "synopsis"),
          shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(6.dp)),
          colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White.copy(alpha = 0.06f),
            contentColor = Foreground,
            focusedContentColor = Foreground,
          ),
          scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        ) {
          Text(
            movie.synopsis,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(4.dp),
          )
        }
      }
      val servers = movie.episodes
      if (movie.type == MovieType.SERIES && !servers.isNullOrEmpty()) {
        EpisodeSection(
          servers = servers,
          selectedServer = selectedServer,
          onSelectServer = { selectedServer = it },
          onSelectEpisode = { episode, serverName -> play(episode, serverName) },
          focusMemory = focusMemory,
        )
      }
    }
    movie.genres.firstOrNull()?.let { genre -> RelatedMoviesRow(genre.slug, genre.name, movie.slug, navigate) }
  }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataRow(movie: Movie) {
  val meta = Color.White.copy(alpha = 0.8f)
  val rating = movie.tmdbRating
  FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    if (movie.releaseYear > 0) Text(movie.releaseYear.toString(), color = meta, fontSize = 14.sp)
    if (movie.quality.isNotEmpty()) Text(movie.quality, color = meta, fontSize = 14.sp)
    if (movie.language.isNotEmpty()) Text(movie.language, color = meta, fontSize = 14.sp)
    if (movie.duration.isNotEmpty()) Text(movie.duration, color = meta, fontSize = 14.sp)
    if (rating != null) Text("★ ${formatRating(rating)}", color = Warning, fontSize = 14.sp)
    if (movie.status == MovieStatus.UPDATING) {
      Text(
        "Đang cập nhật",
        color = Warning,
        fontSize = 12.sp,
        modifier = Modifier.background(Warning.copy(alpha = 0.2f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenreChips(movie: Movie) {
  FlowRow(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    movie.genres.forEach { genre ->
      Text(genre.name, fontSize = 12.sp, modifier = Modifier.background(SurfaceSecondary, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp))
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeSection(
  servers: List<EpisodeServer>,
  selectedServer: Int,
  onSelectServer: (Int) -> Unit,
  onSelectEpisode: (Episode, String) -> Unit,
  focusMemory: FocusMemory,
) {
  val server = servers.getOrNull(selectedServer) ?: return
  Column(Modifier.padding(bottom = 32.dp)) {
    Text("Danh sách tập", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
    if (servers.size > 1) {
      Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        servers.forEachIndexed { index, s ->
          TvButton(
            onClick = { onSelectServer(index) },
            label = s.serverName,
            variant = if (index == selectedServer) ButtonVariant.PRIMARY else ButtonVariant.OUTLINE,
            modifier = Modifier.restorableFocus(focusMemory, "server:$index"),
          )
        }
      }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides CenteredBringIntoViewSpec) {
      LazyRow(
        modifier = Modifier.trapHorizontalFocus().focusRestorer(),
        contentPadding = PaddingValues(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        itemsIndexed(server.episodes, key = { index, episode -> "${episode.slug}:$index" }) { _, episode ->
          EpisodeCard(
            episode = episode,
            onSelect = { onSelectEpisode(episode, server.serverName) },
            modifier = Modifier.restorableFocus(focusMemory, "episode:${server.serverName}:${episode.slug}"),
          )
        }
      }
    }
  }
}

/** An episode chip. [isCurrent] marks the episode playing; [progress] draws the viewer's position under the name. */
@Composable
fun EpisodeCard(
  episode: Episode,
  onSelect: () -> Unit,
  modifier: Modifier = Modifier,
  isCurrent: Boolean = false,
  progress: Float? = null,
) {
  val shape = RoundedCornerShape(8.dp)
  var focused by remember { mutableStateOf(false) }
  Surface(
    onClick = onSelect,
    modifier = modifier.widthIn(min = 40.dp).onFocusChanged { focused = it.isFocused },
    shape = ClickableSurfaceDefaults.shape(shape),
    colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    border = ClickableSurfaceDefaults.border(
      border = Border(BorderStroke(2.dp, if (isCurrent) Accent else Color.Transparent), shape = shape),
      focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
    ),
  ) {
    Column(Modifier.padding(8.dp).align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        episode.name,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        color = if (focused || isCurrent) Color.White else Muted,
      )
      if (progress != null) com.movieapp.tv.ui.components.ProgressLine(progress, 2.dp, Modifier.padding(top = 8.dp).widthIn(min = 40.dp))
    }
  }
}

@Composable
private fun RelatedMoviesRow(genreSlug: String, genreLabel: String, excludeSlug: String, navigate: (NavKey) -> Unit) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()
  val query = rememberQuery(container.movies.genreMovies(genreSlug, lead))
  val related = remember(query.data, excludeSlug) { query.data?.items.orEmpty().filter { it.slug != excludeSlug }.take(RELATED_LIMIT) }
  Box(Modifier.padding(horizontal = 16.dp)) {
    ContentRow(
      title = "Phim $genreLabel",
      items = related,
      isLoading = query.isLoading,
      isError = query.isError,
      onRetry = query.retry,
      actions = rememberCardActions(navigate),
      focusMemory = rememberFocusMemory(),
      rowKey = "related",
    )
  }
}

@Composable
private fun DetailSkeleton() {
  Column(Modifier.fillMaxSize()) {
    Column(
      Modifier.fillMaxWidth().height(480.dp).background(SurfaceColor)
        .background(Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Black.copy(alpha = 0.3f), 1f to ShadeGrey))
        .padding(32.dp),
      verticalArrangement = Arrangement.Bottom,
    ) {
      Box(Modifier.padding(bottom = 12.dp).fillMaxWidth(0.66f).height(32.dp).background(SurfaceSecondary, RoundedCornerShape(4.dp)))
      Box(Modifier.padding(bottom = 12.dp).fillMaxWidth(0.33f).height(16.dp).background(SurfaceSecondary, RoundedCornerShape(4.dp)))
      Box(Modifier.padding(bottom = 16.dp).fillMaxWidth(0.5f).height(16.dp).background(SurfaceSecondary, RoundedCornerShape(4.dp)))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(112.dp, 40.dp).background(SurfaceSecondary, RoundedCornerShape(8.dp)))
        Box(Modifier.size(96.dp, 40.dp).background(SurfaceSecondary, RoundedCornerShape(8.dp)))
      }
    }
    Box(Modifier.padding(horizontal = 32.dp).padding(top = 24.dp)) { SkeletonRow() }
  }
}
