package com.movieapp.tv.ui.top

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.data.trending.RankedMovie
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.components.ButtonVariant
import com.movieapp.tv.ui.components.CardActions
import com.movieapp.tv.ui.components.MovieCard
import com.movieapp.tv.ui.components.RailState
import com.movieapp.tv.ui.components.SkeletonCard
import com.movieapp.tv.ui.components.TvButton
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.home.HeroItem
import com.movieapp.tv.ui.home.HomeBackdrop
import com.movieapp.tv.ui.home.HomeHeroCopy
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Foreground
import com.movieapp.tv.ui.theme.Muted

private const val TOP_COLUMNS = 5
/** Two rows of five fit under the hero, so a ten-title chart is on screen at once; a longer chart scrolls below the hero. */
private val TOP_CARD_WIDTH = 84.dp
private val TOP_CARD_HEIGHT = 126.dp
private val TOP_HERO_HEIGHT = 176.dp
private val RANK_SLOT_WIDTH = 50.dp
private val TopRankStyle = TextStyle(fontSize = 76.sp, lineHeight = 64.sp, fontWeight = FontWeight.ExtraBold, color = Muted, drawStyle = Stroke(width = 3f))

/**
 * The charts as a page: one tab per chart in the feed, in Home's row order, the selected
 * chart's titles in a grid of five columns, and the focused title described above
 * the grid.
 */
@Composable
fun TopScreen(navigate: (NavKey) -> Unit, rail: RailState) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()
  val feed = rememberQuery(container.movies.trendingFeed())
  val charts = feed.data?.lists.orEmpty()
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
  // A saved tab whose chart the feed has since dropped falls back to the first chart.
  val selected = charts.find { it.id == selectedId } ?: charts.firstOrNull()
  val query = selected?.let { rememberQuery(container.movies.trending(it.id, lead)) }
  // Chart titles open on the source that resolved them, as on Home.
  val actions = rememberCardActions(navigate, pinSource = true)
  // Each tab starts with no remembered card, so a tab switch never pulls focus back into the grid.
  val focusMemory = rememberFocusMemory(resetKey = "${lead.id}:${selected?.id}")
  val tabsHaveFocus = remember { mutableStateOf(false) }
  // Read only inside the hero, so a dwell does not recompose the grid.
  val focused = remember { mutableStateOf<RankedMovie?>(null) }
  LaunchedEffect(selected?.id, lead) { focused.value = null }
  val ranked = query?.data.orEmpty()

  val firstCard = remember { FocusRequester() }
  LaunchedEffect(ranked.firstOrNull()?.movie?.id) {
    if (ranked.isNotEmpty() && focusMemory.current == null && !rail.isInUse && !tabsHaveFocus.value) firstCard.requestFocusIfAttached()
  }

  Box(Modifier.fillMaxSize()) {
    TopHero({ focused.value }, fallback = ranked.firstOrNull(), selected?.title.orEmpty())
    Column(Modifier.fillMaxSize().padding(start = 28.dp, top = 20.dp, end = 30.dp)) {
      // The feed decides how many tabs there are, so the row scrolls the focused tab into view.
      Row(
        Modifier.onFocusChanged { tabsHaveFocus.value = it.hasFocus }.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        charts.forEachIndexed { index, chart ->
          CategoryTab(
            chart.tabTitle,
            selected = chart.id == selected?.id,
            onSelect = { selectedId = chart.id },
            // Nothing sits right of the tabs, and a geometric search would drop into the grid below.
            modifier = if (index == charts.lastIndex) Modifier.focusProperties { right = FocusRequester.Cancel } else Modifier,
          )
        }
        selected?.description?.takeIf { it.isNotEmpty() }?.let {
          Text(it, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
        }
      }
      Box(Modifier.height(TOP_HERO_HEIGHT + 12.dp))
      when {
        selected == null || query == null -> if (feed.isLoading) SkeletonGrid() else ChartError(onRetry = feed.retry)
        query.isLoading -> SkeletonGrid()
        query.isError || ranked.isEmpty() -> ChartError(onRetry = query.retry)
        else -> ChartGrid(ranked, selected.id, actions, focusMemory, firstCard, onDwell = { focused.value = it }, Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun ChartError(onRetry: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Không thể tải bảng xếp hạng", color = Muted, fontSize = 14.sp)
    TvButton(onClick = onRetry, label = "Thử lại", variant = ButtonVariant.SECONDARY)
  }
}

/** The focused title's backdrop and facts; the only reader of [focused]. */
@Composable
private fun TopHero(focused: () -> RankedMovie?, fallback: RankedMovie?, chartTitle: String) {
  val shown = focused() ?: fallback
  HomeBackdrop(shown?.movie)
  HomeHeroCopy(
    shown?.let { HeroItem(it.movie, "#${it.rank} · $chartTitle") },
    Modifier.padding(start = 28.dp, top = 72.dp).height(TOP_HERO_HEIGHT),
  )
}

/** A tab switches as focus reaches it, as TV tab rows do; every chart comes from one cached feed. */
@Composable
private fun CategoryTab(label: String, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    onClick = onSelect,
    modifier = modifier.onFocusChanged { if (it.isFocused && !selected) onSelect() },
    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
    colors = ClickableSurfaceDefaults.colors(
      containerColor = if (selected) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.1f),
      contentColor = if (selected) AccentForeground else Color.White.copy(alpha = 0.85f),
      focusedContainerColor = Foreground,
      focusedContentColor = AccentForeground,
    ),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Accent), shape = RoundedCornerShape(50))),
  ) {
    Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
  }
}

@Composable
private fun ChartGrid(
  ranked: List<RankedMovie>,
  chartId: String,
  actions: CardActions,
  focusMemory: FocusMemory,
  firstCard: FocusRequester,
  onDwell: (RankedMovie) -> Unit,
  modifier: Modifier = Modifier,
) {
  val first = ranked.first()
  // Each chart opens at its top; one state shared across tabs would land a 40-title chart's
  // offset on the next chart. Saved, so returning from a title's detail keeps the offset.
  val scroll = rememberSaveable(chartId, saver = ScrollState.Saver) { ScrollState(0) }
  Column(
    // The padding keeps a focused card's scale-up inside the scrolling area's clip.
    modifier.verticalScroll(scroll).focusRestorer().padding(top = 6.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    ranked.chunked(TOP_COLUMNS).forEach { row ->
      Row {
        row.forEach { entry ->
          Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            // Tucked under the card's left edge, as on Home's chart rows.
            // A fixed slot lets a two-digit rank spill left instead of squeezing its card.
            Text(
              entry.rank.toString(),
              style = TopRankStyle,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.width(RANK_SLOT_WIDTH).wrapContentWidth(Alignment.End, unbounded = true).offset(x = 10.dp).zIndex(0f),
            )
            MovieCard(
              movie = entry.movie,
              progress = actions.progress(entry.movie),
              onClick = { actions.select(entry.movie) },
              onDwell = {
                actions.dwell(entry.movie)
                onDwell(entry)
              },
              focusMemory = focusMemory,
              focusKey = "top:$chartId:${entry.movie.id}",
              width = TOP_CARD_WIDTH,
              imageHeight = TOP_CARD_HEIGHT,
              modifier = Modifier.zIndex(1f).then(if (entry === first) Modifier.focusRequester(firstCard) else Modifier),
            )
          }
        }
        // A short last row keeps its cells the width of a full row's.
        repeat(TOP_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
      }
    }
  }
}

@Composable
private fun SkeletonGrid() {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    repeat(2) {
      Row {
        repeat(TOP_COLUMNS) {
          Box(Modifier.weight(1f).padding(start = RANK_SLOT_WIDTH - 10.dp)) { SkeletonCard(width = TOP_CARD_WIDTH, height = TOP_CARD_HEIGHT) }
        }
      }
    }
  }
}
