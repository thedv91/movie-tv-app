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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Replay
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
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.DetailRoute
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.PlayerRoute
import com.movieapp.tv.data.image.BACKDROP_IMAGE_QUALITY
import com.movieapp.tv.data.image.BACKDROP_IMAGE_WIDTH
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.data.store.isFinished
import com.movieapp.tv.data.trending.ChartPosition
import com.movieapp.tv.ui.top.label
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.WatchProgress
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
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.AccentText
import com.movieapp.tv.ui.theme.Background
import com.movieapp.tv.ui.theme.Foreground
import com.movieapp.tv.ui.theme.Muted
import com.movieapp.tv.ui.theme.ShadeGrey
import com.movieapp.tv.ui.theme.Surface as SurfaceColor
import com.movieapp.tv.ui.theme.SurfaceSecondary
import com.movieapp.tv.ui.theme.Warning
import kotlinx.coroutines.launch

private const val RELATED_LIMIT = 15
/** Long series get one chip per range of this many episodes, so the row stays short enough to scroll. */
private const val EPISODES_PER_RANGE = 12
private val TrailerPink = Color(0xFFEC4899)
private val SynopsisColor = Color(0xFFC4C4CC)
private val PAGE_START = 48.dp
private val HERO_HEIGHT = 360.dp
private val EPISODE_TILE_WIDTH = 150.dp
private val EPISODE_TILE_HEIGHT = 84.dp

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
  val container = LocalAppContainer.current
  val session = container.session
  // The session's copy changes whenever the player saves, so returning from it refreshes the button.
  val unfinished by session.progress.collectAsState()
  val records = remember(unfinished, movie.id) { session.movieProgress(movie.id) }
  // Opens on the server the main button resumes on, so the chips and tiles show what it plays.
  var selectedServer by rememberSaveable { mutableIntStateOf(resumeServerIndex(movie, records)) }
  var synopsisExpanded by rememberSaveable { mutableStateOf(false) }
  val server = movie.episodes?.getOrNull(selectedServer)
  val action = remember(movie, server, records) { server?.let { playAction(movie, it.serverName, records) } }
  // Episode slugs differ per source, so another source's record would mark the wrong tile.
  val sourceRecords = remember(records, movie.sourceId) { records.filter { it.sourceId == null || it.sourceId == movie.sourceId?.id } }
  val canPlay = action != null && movie.status != MovieStatus.TRAILER
  val chartPosition = rememberQuery(container.movies.chartPositions()).data?.get(movie.slug)
  val focusMemory = rememberFocusMemory(initial = if (canPlay) "play" else "back")

  fun play(episode: Episode, serverName: String, startPosition: Double = 0.0, fromStart: Boolean = false) {
    // Keeps the player on the source this page loaded from.
    navigate(PlayerRoute(movie.slug, episode.slug, serverName, startPosition, movie.sourceId?.id, fromStart))
  }

  val scrollState = rememberScrollState()
  val scope = rememberCoroutineScope()
  Box(Modifier.fillMaxSize()) {
    DetailBackdrop(movie)
    CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
      Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
        Box(
          Modifier
            .fillMaxWidth()
            .heightIn(min = HERO_HEIGHT)
            // The hero holds the top-most focus targets, and bringing one into view would leave the
            // rest of it cut off, with no target left to move up to.
            .onFocusChanged { if (it.hasFocus) scope.launch { scrollState.animateScrollTo(0) } },
        ) {
          Column(Modifier.padding(start = PAGE_START, top = 64.dp, bottom = 20.dp).widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            HeroFacts(movie, chartPosition)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(movie.title, color = Color.White, fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
              if (movie.status == MovieStatus.TRAILER) Text("Trailer", color = TrailerPink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            if (movie.originalTitle.isNotEmpty()) Text(movie.originalTitle, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
            MetadataRow(movie)
            if (movie.synopsis.isNotEmpty()) {
              Surface(
                onClick = { synopsisExpanded = !synopsisExpanded },
                modifier = Modifier.widthIn(max = 440.dp).restorableFocus(focusMemory, "synopsis"),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(6.dp)),
                colors = ClickableSurfaceDefaults.colors(
                  containerColor = Color.Transparent,
                  focusedContainerColor = Color.White.copy(alpha = 0.06f),
                  contentColor = SynopsisColor,
                  focusedContentColor = Foreground,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
              ) {
                Text(
                  movie.synopsis,
                  fontSize = 12.sp,
                  lineHeight = 18.sp,
                  maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(vertical = 2.dp),
                )
              }
            }
            if (canPlay) {
              Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton(
                  onClick = { play(action.episode, action.serverName, action.startPosition, action.fromStart) },
                  label = action.label,
                  icon = Icons.Filled.PlayArrow,
                  variant = ButtonVariant.PRIMARY,
                  modifier = Modifier.restorableFocus(focusMemory, "play"),
                )
                if (action.isResume) {
                  TvButton(
                    onClick = { play(action.episode, action.serverName, fromStart = true) },
                    icon = Icons.Filled.Replay,
                    contentDescription = "Xem từ đầu",
                    modifier = Modifier.restorableFocus(focusMemory, "restart"),
                  )
                }
              }
              val sourceLabel = movie.sourceId?.label
              Text(
                listOfNotNull(sourceLabel?.let { "Nguồn $it" }, action.serverName.ifEmpty { null }).joinToString(" · "),
                color = Muted,
                fontSize = 10.sp,
              )
            }
          }
          TvButton(
            onClick = back,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Quay lại",
            modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 14.dp).restorableFocus(focusMemory, "back"),
          )
        }

        val servers = movie.episodes
        if (movie.type == MovieType.SERIES && !servers.isNullOrEmpty()) {
          EpisodeSection(
            servers = servers,
            selectedServer = selectedServer,
            onSelectServer = { selectedServer = it },
            onSelectEpisode = { episode, serverName -> play(episode, serverName) },
            records = sourceRecords,
            initialEpisodeSlug = action?.episode?.slug,
            focusMemory = focusMemory,
          )
        }
        movie.genres.firstOrNull()?.let { genre -> RelatedMoviesRow(genre.slug, genre.name, movie.slug, navigate) }
      }
    }
  }
}

/** Full-bleed artwork, darkened from the left and the bottom where the text sits. */
@Composable
private fun DetailBackdrop(movie: Movie) {
  Box(Modifier.fillMaxSize()) {
    AsyncImage(
      model = sizedImageUrl(movie.posterUrl.ifEmpty { movie.thumbUrl }, BACKDROP_IMAGE_WIDTH, BACKDROP_IMAGE_QUALITY),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Background.copy(alpha = 0.97f), 0.4f to Background.copy(alpha = 0.85f), 0.75f to Background.copy(alpha = 0.15f))))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 0.64f to Background.copy(alpha = 0.95f), 1f to Background)))
  }
}

/** The chart badge, then country and genres. */
@Composable
private fun HeroFacts(movie: Movie, chartPosition: ChartPosition?) {
  val place = listOfNotNull(
    movie.countries.firstOrNull()?.name,
    movie.genres.take(2).joinToString(", ") { it.name }.ifEmpty { null },
  ).joinToString(" · ")
  if (chartPosition == null && place.isEmpty()) return
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    if (chartPosition != null) {
      Text(
        "#${chartPosition.rank} xem nhiều · ${chartPosition.category.label}",
        color = AccentText,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(Accent.copy(alpha = 0.16f), RoundedCornerShape(5.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
    if (place.isNotEmpty()) Text(place, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataRow(movie: Movie) {
  val meta = Color(0xFFE4E4E7)
  val rating = movie.tmdbRating
  val episodes = movie.episodeCurrent.ifEmpty { null }.takeIf { movie.type == MovieType.SERIES }
  FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
    if (rating != null) {
      Text(
        "★ ${formatRating(rating)}",
        color = AccentForeground,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.background(Accent, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
    if (movie.releaseYear > 0) Text(movie.releaseYear.toString(), color = meta, fontSize = 12.sp)
    if (movie.quality.isNotEmpty()) Text(movie.quality, color = meta, fontSize = 12.sp)
    if (movie.language.isNotEmpty()) Text(movie.language, color = meta, fontSize = 12.sp)
    if (movie.duration.isNotEmpty()) Text(movie.duration, color = meta, fontSize = 12.sp)
    if (episodes != null) Text(episodes, color = meta, fontSize = 12.sp)
    if (movie.status == MovieStatus.UPDATING) {
      Text(
        "Đang cập nhật",
        color = Warning,
        fontSize = 11.sp,
        modifier = Modifier.background(Warning.copy(alpha = 0.2f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
      )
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
  records: List<WatchProgress>,
  initialEpisodeSlug: String?,
  focusMemory: FocusMemory,
) {
  val server = servers.getOrNull(selectedServer) ?: return
  val ranges = remember(server) { server.episodes.chunked(EPISODES_PER_RANGE) }
  var selectedRange by rememberSaveable(server.serverName) {
    mutableIntStateOf(ranges.indexOfFirst { range -> range.any { it.slug == initialEpisodeSlug } }.coerceAtLeast(0))
  }
  val shown = ranges.getOrNull(selectedRange) ?: ranges.firstOrNull().orEmpty()
  val latest = remember(records) { records.maxByOrNull { it.updatedAt } }
  val recordBySlug = remember(records) { records.groupBy { it.episodeSlug }.mapValues { (_, list) -> list.maxBy { it.updatedAt } } }

  Column(Modifier.padding(start = PAGE_START, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("Tập phim", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
      if (ranges.size > 1) {
        ranges.forEachIndexed { index, range ->
          PillButton(
            label = "${range.first().name}–${range.last().name}",
            selected = index == selectedRange,
            onClick = { selectedRange = index },
            modifier = Modifier.restorableFocus(focusMemory, "range:${server.serverName}:$index"),
          )
        }
      }
    }
    if (servers.size > 1) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        servers.forEachIndexed { index, s ->
          PillButton(
            label = s.serverName,
            selected = index == selectedServer,
            onClick = { onSelectServer(index) },
            modifier = Modifier.restorableFocus(focusMemory, "server:$index"),
          )
        }
      }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides CenteredBringIntoViewSpec) {
      LazyRow(
        modifier = Modifier.trapHorizontalFocus().focusRestorer(),
        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
      ) {
        itemsIndexed(shown, key = { index, episode -> "${episode.slug}:$index" }) { _, episode ->
          val record = recordBySlug[episode.slug]
          EpisodeTile(
            episode = episode,
            record = record,
            isLatest = record != null && record === latest,
            onSelect = { onSelectEpisode(episode, server.serverName) },
            modifier = Modifier.restorableFocus(focusMemory, "episode:${server.serverName}:${episode.slug}"),
          )
        }
      }
    }
  }
}

@Composable
private fun PillButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = if (selected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.1f),
      contentColor = if (selected) AccentForeground else Color(0xFFD4D4D8),
      focusedContainerColor = Foreground,
      focusedContentColor = AccentForeground,
    ),
    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Accent), shape = RoundedCornerShape(50))),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
  ) {
    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
  }
}

/** One episode: its number, the viewer's progress on it, and whether it is being watched or done. */
@Composable
private fun EpisodeTile(episode: Episode, record: WatchProgress?, isLatest: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
  val fraction = record?.takeIf { it.durationSeconds > 0 }?.let { (it.positionSeconds / it.durationSeconds).toFloat().coerceIn(0f, 1f) }
  val status = when {
    record?.isFinished() == true -> "đã xem"
    isLatest -> "đang xem"
    else -> null
  }
  val shape = RoundedCornerShape(8.dp)
  Surface(
    onClick = onSelect,
    modifier = modifier.size(EPISODE_TILE_WIDTH, EPISODE_TILE_HEIGHT),
    shape = ClickableSurfaceDefaults.shape(shape),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = if (isLatest) SurfaceSecondary else SurfaceColor,
      contentColor = Color(0xFFE4E4E7),
      focusedContainerColor = Foreground,
      focusedContentColor = AccentForeground,
    ),
    border = ClickableSurfaceDefaults.border(
      border = Border(BorderStroke(1.dp, if (isLatest) Accent.copy(alpha = 0.6f) else Color.Transparent), shape = shape),
      focusedBorder = Border(BorderStroke(2.dp, Accent), shape = shape),
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
  ) {
    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
      Text(episode.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (status != null) Text(status, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LocalContentColor.current.copy(alpha = 0.7f))
        if (fraction != null) com.movieapp.tv.ui.components.ProgressLine(fraction, 3.dp, Modifier.fillMaxWidth())
      }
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

private fun resumeServerIndex(movie: Movie, records: List<WatchProgress>): Int {
  val servers = movie.episodes ?: return 0
  val resumeServer = servers.firstOrNull()?.let { playAction(movie, it.serverName, records)?.serverName } ?: return 0
  return servers.indexOfFirst { it.serverName == resumeServer }.coerceAtLeast(0)
}
