package com.movieapp.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.movieapp.tv.data.trending.RankedMovie
import com.movieapp.tv.ui.common.FocusMemory
import com.movieapp.tv.ui.common.trapHorizontalFocus
import com.movieapp.tv.ui.theme.Muted

private val RANKED_CARD_WIDTH = 112.dp
private val RANKED_CARD_HEIGHT = 168.dp
private val RankStyle = TextStyle(fontSize = 104.sp, lineHeight = 88.sp, fontWeight = FontWeight.ExtraBold, color = Muted, drawStyle = Stroke(width = 4f))

/**
 * A chart row: each card sits beside its chart position drawn as a large outlined numeral.
 * The numeral is the one text a card lays out at rest; the lazy row lays out only the cards
 * on screen, so the cost stays within what [MovieCard] avoids for long rows however long the
 * chart is.
 */
@Composable
fun RankedRow(
  title: String,
  items: List<RankedMovie>,
  isLoading: Boolean,
  isError: Boolean,
  onRetry: () -> Unit,
  actions: CardActions,
  onDwell: (RankedMovie) -> Unit,
  focusMemory: FocusMemory,
  rowKey: String,
  modifier: Modifier = Modifier,
  leftExits: Boolean = false,
) {
  if (isLoading || isError || items.isEmpty()) {
    // The plain row already draws the skeleton, the retry and the empty case.
    ContentRow(title, emptyList(), isLoading, actions, focusMemory, rowKey, modifier, isError, onRetry, RANKED_CARD_WIDTH, RANKED_CARD_HEIGHT)
    return
  }
  PreloadCardImages(remember(items) { items.map { it.movie } })
  Column(modifier.padding(bottom = 32.dp)) {
    RowHeading(title)
    LazyRow(
      state = rememberCardRowState(),
      modifier = Modifier.trapHorizontalFocus(leftExits).focusRestorer(),
      contentPadding = PaddingValues(16.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      items(items, key = { "${it.rank}:${it.movie.id}" }, contentType = { "ranked" }) { ranked ->
        Row(verticalAlignment = Alignment.Bottom) {
          // Tucked under the card's left edge, as chart rows usually draw it.
          Text(ranked.rank.toString(), style = RankStyle, modifier = Modifier.offset(x = 14.dp).zIndex(0f))
          MovieCard(
            movie = ranked.movie,
            progress = actions.progress(ranked.movie),
            onClick = { actions.select(ranked.movie) },
            onDwell = { onDwell(ranked) },
            focusMemory = focusMemory,
            focusKey = "$rowKey:${ranked.movie.id}",
            width = RANKED_CARD_WIDTH,
            imageHeight = RANKED_CARD_HEIGHT,
            modifier = Modifier.zIndex(1f),
          )
        }
      }
    }
  }
}
