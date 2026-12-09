package com.movieapp.tv.ui.home

import com.movieapp.tv.data.tryOrNull
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Text
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.data.trending.RankedMovie
import com.movieapp.tv.data.trending.TrendingList
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.ui.common.CenteredBringIntoViewSpec
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.QueryUi
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.components.CardActions
import com.movieapp.tv.ui.components.ConfirmDialog
import com.movieapp.tv.ui.components.ContentRow
import com.movieapp.tv.ui.components.RailState
import com.movieapp.tv.ui.components.RankedRow
import com.movieapp.tv.ui.components.TvButton
import com.movieapp.tv.ui.components.preloadCardImages
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.theme.Muted
import kotlinx.coroutines.launch

private val HOME_LIST_ROWS = listOf(
  "phim-le" to "Phim Lẻ",
  "phim-bo" to "Phim Bộ",
  "hoat-hinh" to "Hoạt Hình",
  "tv-shows" to "TV Shows",
)

/** Heads the one placeholder row Home shows while the feed that lists the charts is loading or failed. */
private const val CHARTS_PLACEHOLDER_TITLE = "Bảng xếp hạng"

private val HOME_GENRE_SLUGS = listOf(
  "co-trang", "tinh-cam", "chinh-kich", "hanh-dong", "hai-huoc", "vien-tuong", "khoa-hoc", "kinh-dien", "kinh-di",
)

private val GENRE_LABELS = mapOf(
  "hanh-dong" to "Hành Động",
  "tinh-cam" to "Tình Cảm",
  "kinh-di" to "Kinh Dị",
  "vien-tuong" to "Viễn Tưởng",
  "vo-thuat" to "Võ Thuật",
)

/** Home rows use smaller posters than grids, so a row fits under the hero with the next one peeking. */
private val HOME_CARD_WIDTH = 120.dp
private val HOME_CARD_HEIGHT = 180.dp
private val HERO_COPY_TOP = 36.dp
private val HERO_COPY_HEIGHT = 228.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(navigate: (NavKey) -> Unit, rail: RailState) {
  val container = LocalAppContainer.current
  val session = container.session
  val lead by session.preferredSource.collectAsState()
  val profileId by session.activeProfileId.collectAsState()
  val continueItems by container.continueWatching.items.collectAsState()
  val featured = rememberQuery(container.movies.featured(lead))
  val chartFeed = rememberQuery(container.movies.trendingFeed())
  val chartLists = chartFeed.data?.lists.orEmpty()
  // The feed decides how many charts there are, so each row's query is keyed by its chart.
  val trending = chartLists.associate { list -> list.id to key(list.id) { rememberQuery(container.movies.trending(list.id, lead)) } }

  // Fires on entering Home, on every return to the foreground, and when the profile or source changes.
  LifecycleResumeEffect(profileId, lead) {
    container.continueWatching.refresh()
    onPauseOrDispose {}
  }

  var confirmExit by remember { mutableStateOf(false) }
  // Back moves focus to the rail first, so leaving the app takes a second, deliberate press.
  BackHandler { if (rail.hasFocus) confirmExit = true else rail.focus() }
  val activity = LocalActivity.current
  if (confirmExit) {
    ConfirmDialog(
      title = "Thoát ứng dụng?",
      message = "Bạn có chắc muốn thoát không?",
      cancelLabel = "Không",
      confirmLabel = "Thoát",
      onCancel = { confirmExit = false },
      onConfirm = { activity?.finish() },
    )
  }

  if (featured.isError && featured.data == null) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
      Text("Không thể tải nội dung", fontSize = 18.sp)
      Text("Vui lòng kiểm tra kết nối mạng", fontSize = 14.sp, color = Muted)
      TvButton(onClick = featured.retry, label = "Thử lại")
    }
    return
  }

  val focusMemory = rememberFocusMemory(resetKey = lead)
  // Read only inside HeroLayer: a read here would recompose every row on each dwell.
  val focusedHero = remember { mutableStateOf<HeroItem?>(null) }
  // A source switch from the rail reloads every row; the old source's title must not stay up.
  LaunchedEffect(lead) { focusedHero.value = null }
  // Continue Watching titles carry the source their progress was recorded on.
  val cardActions = rememberCardActions(navigate, pinSource = true)
  val actions = remember(cardActions) {
    CardActions(
      select = cardActions.select,
      dwell = { movie ->
        cardActions.dwell(movie)
        focusedHero.value = HeroItem(movie)
      },
      progress = cardActions.progress,
      chartPosition = cardActions.chartPosition,
    )
  }
  val featuredItems = featured.data.orEmpty()
  val continueMovies = remember(continueItems) { continueItems.orEmpty().map { it.movie } }
  val fallbackHero = (continueMovies.firstOrNull() ?: featuredItems.firstOrNull())?.let { HeroItem(it) }

  val listState = rememberLazyListState()
  val content = remember { FocusRequester() }
  // Waits for Continue Watching, so the first focus lands on its first card rather than on a
  // row below it that happened to load sooner. Entering the list lands on its top-most card;
  // while every row above the fold is still a skeleton there is none, so each row that
  // finishes loading asks again until a card holds focus and so has a key in focusMemory.
  val firstRowsSettled = continueItems != null && !featured.isLoading
  val trendingRowsLoading = trending.values.count { it.isLoading } + (if (chartFeed.isLoading) 1 else 0)
  LaunchedEffect(firstRowsSettled, trendingRowsLoading) {
    if (firstRowsSettled && focusMemory.current == null && !rail.isInUse) content.requestFocusIfAttached()
  }

  WarmHomeRows(lead, ready = !featured.isLoading)

  Box(Modifier.fillMaxSize()) {
    HeroLayer { focusedHero.value ?: fallbackHero }
    CompositionLocalProvider(LocalBringIntoViewSpec provides CenteredBringIntoViewSpec) {
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier
          .fillMaxSize()
          .padding(top = HERO_COPY_TOP + HERO_COPY_HEIGHT)
          .focusRequester(content),
      ) {
        val continueList = continueItems
        if (continueList == null || continueList.isNotEmpty()) {
          item(key = "continue", contentType = "row") {
            ContentRow(
              title = "Xem tiếp",
              items = continueMovies,
              isLoading = continueList == null,
              actions = actions,
              focusMemory = focusMemory,
              rowKey = "continue",
              cardWidth = HOME_CARD_WIDTH,
              cardHeight = HOME_CARD_HEIGHT,
              leftExits = true,
            )
          }
        }
        if (chartFeed.data == null) {
          // Until the feed says which charts exist, one row holds their place and offers its retry.
          item(key = "trending:placeholder", contentType = "ranked") {
            RankedRow(
              title = CHARTS_PLACEHOLDER_TITLE,
              items = emptyList(),
              isLoading = chartFeed.isLoading,
              isError = chartFeed.isError,
              onRetry = chartFeed.retry,
              actions = actions,
              onDwell = {},
              focusMemory = focusMemory,
              rowKey = "trending:placeholder",
              leftExits = true,
            )
          }
        }
        chartLists.forEach { list ->
          item(key = "trending:${list.id}", contentType = "ranked") {
            TrendingRow(list, trending.getValue(list.id), actions, focusMemory, onDwell = { ranked ->
              cardActions.dwell(ranked.movie)
              focusedHero.value = HeroItem(ranked.movie, "#${ranked.rank} · ${list.title}")
            })
          }
        }
        item(key = "featured", contentType = "row") {
          ContentRow(
            title = "Phim mới cập nhật",
            items = featuredItems,
            isLoading = featured.isLoading,
            isError = featured.isError,
            onRetry = featured.retry,
            actions = actions,
            focusMemory = focusMemory,
            rowKey = "featured",
            cardWidth = HOME_CARD_WIDTH,
            cardHeight = HOME_CARD_HEIGHT,
            leftExits = true,
          )
        }
        HOME_LIST_ROWS.forEach { (slug, title) ->
          item(key = "list:$slug", contentType = "row") { ListRow(slug, title, lead, actions, focusMemory) }
        }
        HOME_GENRE_SLUGS.forEach { slug ->
          item(key = "genre:$slug", contentType = "row") { GenreRow(slug, lead, actions, focusMemory) }
        }
      }
    }
  }
}

/** The focused title's backdrop and copy above the rows; the only reader of the focused hero. */
@Composable
private fun HeroLayer(hero: () -> HeroItem?) {
  val item = hero()
  HomeBackdrop(item?.movie)
  HomeHeroCopy(item, Modifier.padding(start = 16.dp, top = HERO_COPY_TOP).height(HERO_COPY_HEIGHT))
}

/** Cards per row whose artwork is fetched before the row scrolls into view. */
private const val WARMED_IMAGES_PER_ROW = 6

/**
 * A lazy column composes a row only when it scrolls into view, so its data and artwork
 * would start loading then and the viewer would see skeletons. Once the hero has its
 * data, this fetches every row and the first cards' artwork in the background.
 */
@Composable
private fun WarmHomeRows(lead: SourceId, ready: Boolean) {
  val container = LocalAppContainer.current
  val context = LocalContext.current
  LaunchedEffect(lead, ready) {
    if (!ready) return@LaunchedEffect
    val rows = HOME_LIST_ROWS.map { (slug, _) -> container.movies.list(slug, lead) } +
      HOME_GENRE_SLUGS.map { slug -> container.movies.genreMovies(slug, lead) }
    rows.forEach { query ->
      launch {
        val page = tryOrNull { container.queryCache.get(query) } ?: return@launch
        preloadCardImages(context, page.items, WARMED_IMAGES_PER_ROW)
      }
    }
    launch {
      val charts = tryOrNull { container.queryCache.get(container.movies.trendingFeed()) }?.lists.orEmpty()
      charts.forEach { list ->
        launch {
          val ranked = tryOrNull { container.queryCache.get(container.movies.trending(list.id, lead)) } ?: return@launch
          preloadCardImages(context, ranked.map { it.movie }, WARMED_IMAGES_PER_ROW)
        }
      }
    }
  }
}

@Composable
private fun ListRow(slug: String, title: String, lead: SourceId, actions: CardActions, focusMemory: FocusMemory) {
  val query = rememberQuery(LocalAppContainer.current.movies.list(slug, lead))
  ContentRow(
    title = title,
    items = query.data?.items.orEmpty(),
    isLoading = query.isLoading,
    isError = query.isError,
    onRetry = query.retry,
    actions = actions,
    focusMemory = focusMemory,
    rowKey = "list:$slug",
    cardWidth = HOME_CARD_WIDTH,
    cardHeight = HOME_CARD_HEIGHT,
    leftExits = true,
  )
}

@Composable
private fun TrendingRow(
  list: TrendingList,
  query: QueryUi<List<RankedMovie>>,
  actions: CardActions,
  focusMemory: FocusMemory,
  onDwell: (RankedMovie) -> Unit,
) {
  RankedRow(
    title = list.title,
    items = query.data.orEmpty(),
    isLoading = query.isLoading,
    isError = query.isError,
    onRetry = query.retry,
    actions = actions,
    onDwell = onDwell,
    focusMemory = focusMemory,
    rowKey = "trending:${list.id}",
    leftExits = true,
  )
}

@Composable
private fun GenreRow(slug: String, lead: SourceId, actions: CardActions, focusMemory: FocusMemory) {
  val query = rememberQuery(LocalAppContainer.current.movies.genreMovies(slug, lead))
  // VSMov answers with an empty title, which would leave the row unlabelled.
  val title = query.data?.title?.ifEmpty { null } ?: GENRE_LABELS[slug] ?: slug
  ContentRow(
    title = title,
    items = query.data?.items.orEmpty(),
    isLoading = query.isLoading,
    isError = query.isError,
    onRetry = query.retry,
    actions = actions,
    focusMemory = focusMemory,
    rowKey = "genre:$slug",
    cardWidth = HOME_CARD_WIDTH,
    cardHeight = HOME_CARD_HEIGHT,
    leftExits = true,
  )
}
