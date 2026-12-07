package com.movieapp.tv.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.movieapp.tv.data.image.BACKDROP_IMAGE_QUALITY
import com.movieapp.tv.data.image.BACKDROP_IMAGE_WIDTH
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.ui.common.formatRating
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Background
import com.movieapp.tv.ui.theme.Muted

private const val BACKDROP_FADE_MS = 300

// The old copy is mostly gone before the new one is readable: two titles at half opacity on the same spot read as noise.
private const val COPY_FADE_OUT_MS = 150
private const val COPY_FADE_IN_MS = 250
private const val COPY_FADE_IN_DELAY_MS = 75

/** What the top of Home describes: the card that last held focus, and its chart position when it came from a chart row. */
data class HeroItem(val movie: Movie, val badge: String? = null)

/** The hero item's landscape artwork across the top right, fading into the page on the left and bottom. */
@Composable
fun HomeBackdrop(movie: Movie?, modifier: Modifier = Modifier) {
  val artworkUrl = movie?.let { sizedImageUrl(it.posterUrl.ifEmpty { it.thumbUrl }, BACKDROP_IMAGE_WIDTH, BACKDROP_IMAGE_QUALITY) }.orEmpty()
  Box(modifier.fillMaxSize()) {
    Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.72f).fillMaxHeight(0.7f)) {
      AnimatedContent(
        targetState = rememberLoadedArtwork(artworkUrl),
        transitionSpec = {
          // The old artwork stays opaque under the new one; fading both at once dims the picture halfway through.
          val exit = if (targetState.isEmpty()) fadeOut(tween(BACKDROP_FADE_MS)) else ExitTransition.KeepUntilTransitionsFinished
          fadeIn(tween(BACKDROP_FADE_MS)) togetherWith exit
        },
        label = "home-backdrop",
      ) { shownUrl ->
        if (shownUrl.isNotEmpty()) {
          AsyncImage(
            model = shownUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Background, Background.copy(alpha = 0.55f), Color.Transparent))))
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Background.copy(alpha = 0.7f), Background))))
    }
  }
}

/**
 * Follows [url] once its image is in the memory cache, so the artwork on screen stays up while
 * the next one downloads. Empty when [url] is empty or fails to load.
 */
@Composable
private fun rememberLoadedArtwork(url: String): String {
  val context = LocalContext.current
  // Starts at the current url, so returning to the screen draws its artwork without a fade.
  var loadedUrl by remember { mutableStateOf(url) }
  LaunchedEffect(url) {
    if (url == loadedUrl) return@LaunchedEffect
    val isLoaded = url.isNotEmpty() && SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(url).build()) is SuccessResult
    loadedUrl = if (isLoaded) url else ""
  }
  return loadedUrl
}

/** The hero item's title and facts. It takes no focus; the rows below drive it. */
@Composable
fun HomeHeroCopy(item: HeroItem?, modifier: Modifier = Modifier) {
  Box(modifier) {
    if (item == null) return@Box
    AnimatedContent(
      targetState = item,
      transitionSpec = {
        // No size transform: it would clip the new copy while the box grows from a one-line title to a two-line one.
        fadeIn(tween(COPY_FADE_IN_MS, COPY_FADE_IN_DELAY_MS)) togetherWith fadeOut(tween(COPY_FADE_OUT_MS)) using null
      },
      contentKey = { it.movie.id to it.badge },
      label = "home-hero-copy",
    ) { shown -> HeroFacts(shown) }
  }
}

@Composable
private fun HeroFacts(item: HeroItem) {
  val movie = item.movie
  val rating = movie.tmdbRating
  val kind = listOfNotNull(
    movie.genres.take(3).joinToString(", ") { it.name }.ifEmpty { null },
    movie.countries.firstOrNull()?.name,
  ).joinToString("  ·  ")
  val details = listOfNotNull(
    movie.releaseYear.takeIf { it > 0 }?.toString(),
    movie.quality.uppercase().ifEmpty { null },
    movie.episodeCurrent.ifEmpty { null },
    movie.language.ifEmpty { null },
  ).joinToString("  ·  ")
  Column(Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      if (item.badge != null) {
        Text(
          item.badge,
          color = Accent,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.background(Accent.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
      if (kind.isNotEmpty()) Text(kind, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(movie.title, color = Color.White, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      if (rating != null && rating > 0) {
        Row(
          Modifier.background(Accent, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(Icons.Filled.Star, contentDescription = null, tint = AccentForeground, modifier = Modifier.size(11.dp))
          Text(formatRating(rating), color = AccentForeground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
      if (details.isNotEmpty()) Text(details, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
    if (movie.synopsis.isNotEmpty()) {
      Text(movie.synopsis, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
  }
}
