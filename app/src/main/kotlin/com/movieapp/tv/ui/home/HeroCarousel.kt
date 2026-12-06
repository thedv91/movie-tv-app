package com.movieapp.tv.ui.home

import com.movieapp.tv.ui.common.formatRating
import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.ui.components.ButtonVariant
import com.movieapp.tv.ui.components.TvButton
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Background
import com.movieapp.tv.ui.theme.ShadeGrey
import com.movieapp.tv.ui.theme.Surface as SurfaceColor
import kotlinx.coroutines.delay

private const val ROTATE_INTERVAL_MS = 6000L
private const val MAX_SLIDES = 5
private const val SLIDE_TRANSITION_MS = 200

/** The backdrop is blurred, so detail beyond this width is thrown away anyway. */
private const val BACKDROP_WIDTH = 640
private const val POSTER_IDLE_WIDTH = 60f
private const val POSTER_ACTIVE_WIDTH = 100f
private const val POSTER_RATIO = 1.5f

/**
 * Up to five featured titles over a blurred backdrop. Left and Right step the slides
 * while the "Xem ngay" button holds focus; rotation pauses while it does, so the slide
 * never changes under a viewer about to press it.
 */
@Composable
fun HeroCarousel(
  movies: List<Movie>,
  isLoading: Boolean,
  onSelectMovie: (Movie) -> Unit,
  onFocused: () -> Unit,
  buttonFocusRequester: FocusRequester,
  modifier: Modifier = Modifier,
) {
  val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.64f).dp
  val slides = movies.take(MAX_SLIDES)
  var activeIndex by rememberSaveable { mutableIntStateOf(0) }
  var focused by remember { mutableStateOf(false) }

  LaunchedEffect(focused, slides.size, activeIndex) {
    if (focused || slides.size < 2) return@LaunchedEffect
    delay(ROTATE_INTERVAL_MS)
    activeIndex = (activeIndex + 1) % slides.size
  }

  if (isLoading || slides.isEmpty()) {
    Box(modifier.fillMaxWidth().height(heroHeight).padding(bottom = 24.dp).background(SurfaceColor))
    return
  }
  val movie = slides[activeIndex.coerceAtMost(slides.lastIndex)]

  Box(modifier.fillMaxWidth().height(heroHeight + 24.dp).padding(bottom = 24.dp)) {
    AnimatedContent(
      targetState = movie,
      transitionSpec = { fadeIn(tween(SLIDE_TRANSITION_MS)) togetherWith fadeOut(tween(SLIDE_TRANSITION_MS)) },
      contentKey = { it.id },
      label = "hero-backdrop",
    ) { slide ->
      // Home items carry portrait artwork only; blurred, it works as a colour wash
      // while the poster strip shows the sharp version.
      AsyncImage(
        model = sizedImageUrl(slide.posterUrl, BACKDROP_WIDTH),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().background(SurfaceColor).blur(10.dp),
      )
    }
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(ShadeGrey.copy(alpha = 0.95f), ShadeGrey.copy(alpha = 0.4f), Color.Transparent))))
    Box(
      Modifier.align(Alignment.BottomStart).fillMaxWidth().fillMaxHeight(0.6f)
        // Ends on the page colour so the banner has no visible bottom edge.
        .background(Brush.verticalGradient(listOf(Color.Transparent, Background.copy(alpha = 0.6f), Background))),
    )

    BoxWithConstraints(Modifier.fillMaxSize()) {
      Column(
        Modifier.align(Alignment.BottomStart).padding(start = 48.dp, bottom = 32.dp).widthIn(max = maxWidth * 0.5f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AnimatedContent(
          targetState = movie,
          transitionSpec = { fadeIn(tween(SLIDE_TRANSITION_MS)) togetherWith fadeOut(tween(0)) },
          contentKey = { it.id },
          label = "hero-copy",
        ) { slide -> HeroCopy(slide) }
        // Outside the animated block: re-creating the button would drop the focus it holds.
        TvButton(
          onClick = { onSelectMovie(movie) },
          label = "Xem ngay",
          icon = Icons.Filled.PlayArrow,
          variant = ButtonVariant.PRIMARY,
          modifier = Modifier
            .padding(top = 8.dp)
            .focusRequester(buttonFocusRequester)
            .onFocusChanged {
              focused = it.isFocused
              if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
              val step = when (event.key.nativeKeyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                else -> return@onPreviewKeyEvent false
              }
              // Left and Right never leave the hero; with one slide they do nothing.
              if (event.type == KeyEventType.KeyDown && slides.size > 1) {
                activeIndex = (activeIndex + step + slides.size) % slides.size
              }
              true
            },
        )
      }
    }

    if (slides.size > 1) {
      Row(
        Modifier.align(Alignment.BottomEnd).padding(end = 48.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        slides.forEachIndexed { index, slide -> HeroPoster(slide, isActive = index == activeIndex) }
      }
    }
  }
}

@Composable
private fun HeroCopy(movie: Movie) {
  val rating = movie.tmdbRating
  val details = listOfNotNull(
    movie.releaseYear.takeIf { it > 0 }?.toString(),
    movie.episodeCurrent.ifEmpty { null },
    movie.language.ifEmpty { null },
  ).joinToString("  ·  ")
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (movie.genres.isNotEmpty()) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        movie.genres.take(3).forEach { genre ->
          Text(
            genre.name,
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 12.sp,
            modifier = Modifier
              .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(50))
              .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(50))
              .padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
      }
    }
    Text(movie.title, color = Color.White, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (movie.originalTitle.isNotEmpty()) {
      Text(movie.originalTitle, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      if (rating != null && rating > 0) {
        Row(
          Modifier.background(Accent, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Filled.Star, contentDescription = null, tint = AccentForeground, modifier = Modifier.size(11.dp))
          Text(formatRating(rating), color = AccentForeground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
      if (movie.quality.isNotEmpty()) {
        Text(
          movie.quality.uppercase(),
          color = Color.White,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
      if (details.isNotEmpty()) Text(details, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    if (movie.synopsis.isNotEmpty()) {
      Text(movie.synopsis, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
  }
}

/** The pager: the active slide's poster grows. The image keeps its active size and is scaled, so it is decoded once. */
@Composable
private fun HeroPoster(movie: Movie, isActive: Boolean) {
  val progress by animateFloatAsState(if (isActive) 1f else 0f, tween(SLIDE_TRANSITION_MS), label = "poster")
  val width = POSTER_IDLE_WIDTH + (POSTER_ACTIVE_WIDTH - POSTER_IDLE_WIDTH) * progress
  Box(
    Modifier
      .size(width.dp, (width * POSTER_RATIO).dp)
      .graphicsLayer { alpha = 0.5f + 0.5f * progress }
      .clip(RoundedCornerShape(8.dp))
      .border(BorderStroke(2.dp, if (isActive) Accent else Color.Transparent), RoundedCornerShape(8.dp)),
  ) {
    AsyncImage(
      model = sizedImageUrl(movie.thumbUrl, 200),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .wrapContentSize(Alignment.TopStart, unbounded = true)
        .requiredSize(POSTER_ACTIVE_WIDTH.dp, (POSTER_ACTIVE_WIDTH * POSTER_RATIO).dp)
        .graphicsLayer {
          transformOrigin = TransformOrigin(0f, 0f)
          scaleX = width / POSTER_ACTIVE_WIDTH
          scaleY = width / POSTER_ACTIVE_WIDTH
        }
        .background(SurfaceColor),
    )
  }
}
