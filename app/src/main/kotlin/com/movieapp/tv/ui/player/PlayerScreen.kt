package com.movieapp.tv.ui.player

import com.movieapp.tv.data.tryOrNull
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.PlayerRoute
import com.movieapp.tv.data.image.BACKDROP_IMAGE_QUALITY
import com.movieapp.tv.data.image.BACKDROP_IMAGE_WIDTH
import com.movieapp.tv.data.image.sizedImageUrl
import com.movieapp.tv.data.source.embedReferer
import com.movieapp.tv.data.source.isPlayableEmbedUrl
import com.movieapp.tv.domain.Episode
import com.movieapp.tv.domain.Movie
import com.movieapp.tv.domain.MovieType
import com.movieapp.tv.domain.SourceId
import com.movieapp.tv.domain.SubtitleCue
import com.movieapp.tv.domain.SubtitleTrack
import com.movieapp.tv.domain.WatchProgress
import com.movieapp.tv.ui.detail.episodeLabel
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.components.TvButton
import kotlin.math.ceil
import kotlinx.coroutines.delay

private const val PROGRESS_SAVE_INTERVAL_MS = 10_000L
private const val PROGRESS_TICK_MS = 250L
private const val CONTROLS_AUTO_HIDE_MS = 5_000L
private const val AUTOPLAY_TRIGGER_SECONDS = 20
private const val AUTOPLAY_COUNTDOWN_SECONDS = 10
private const val AUTOPLAY_NEXT_EPISODE_ENABLED = true

/** The episode after [episodeSlug] on [serverName], or null on the last one or an unknown server. */
fun resolveNextEpisode(movie: Movie?, serverName: String, episodeSlug: String): Episode? {
  val server = movie?.episodes?.firstOrNull { it.serverName == serverName } ?: return null
  val index = server.episodes.indexOfFirst { it.slug == episodeSlug }
  if (index == -1 || index + 1 >= server.episodes.size) return null
  return server.episodes[index + 1]
}

@Composable
fun PlayerScreen(route: PlayerRoute, back: () -> Unit, replace: (NavKey) -> Unit) {
  val container = LocalAppContainer.current
  val session = container.session
  val preferred by session.preferredSource.collectAsState()
  val lead = SourceId.fromId(route.source) ?: preferred
  val query = rememberQuery(container.movies.movie(route.slug, lead))
  val movie = query.data

  if (query.isLoading) {
    Box(Modifier.fillMaxSize().background(Color.Black))
    return
  }

  val targetServer = movie?.episodes?.firstOrNull { it.serverName == route.serverName } ?: movie?.episodes?.firstOrNull()
  val targetEpisode = targetServer?.episodes?.firstOrNull { it.slug == route.episodeSlug } ?: targetServer?.episodes?.firstOrNull()
  val streamUrl = targetEpisode?.streamUrl.orEmpty()
  val embedUrl = targetEpisode?.embedUrl?.takeIf(::isPlayableEmbedUrl).orEmpty()
  if (movie == null || targetServer == null || targetEpisode == null || (streamUrl.isEmpty() && embedUrl.isEmpty())) {
    Column(Modifier.fillMaxSize().background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
      Text("Không tìm thấy nguồn phát", color = Color.White, fontSize = 18.sp)
      TvButton(onClick = back, label = "Quay lại")
    }
    return
  }

  val subtitleTracks by produceState(emptyList<SubtitleTrack>(), targetEpisode.embedUrl) {
    value = tryOrNull { container.movies.subtitleTracks(targetEpisode.embedUrl) }.orEmpty()
  }
  val nextEpisode = resolveNextEpisode(movie, route.serverName, route.episodeSlug)
  val profileId by session.activeProfileId.collectAsState()
  val savedProgress = remember(movie.id, targetEpisode.slug) {
    if (route.startPosition > 0 || route.fromStart) null else session.savedProgress(movie.id, targetEpisode.slug)?.takeIf { it.positionSeconds > 0 }
  }

  // Updated from the player's progress tick; read when saving.
  val position = remember { doubleArrayOf(route.startPosition, 0.0) }
  // An embed page spends its first seconds on a bot check and often a pre-roll; it counts as started
  // only once it reports the film playing, so leaving before that saves no 0 s record.
  var playbackStarted by remember { mutableStateOf(savedProgress == null && streamUrl.isNotEmpty()) }

  fun saveProgress() {
    // Until playback starts (the resume question is open, or an embed page has not reached the resume
    // point yet) the position is not the viewer's; saving it would overwrite the record being resumed.
    if (!playbackStarted) return
    session.saveProgress(
      WatchProgress(
        profileId = profileId,
        movieId = movie.id,
        movieSlug = movie.slug,
        episodeSlug = targetEpisode.slug,
        serverName = targetServer.serverName,
        sourceId = movie.sourceId?.id,
        positionSeconds = position[0],
        durationSeconds = position[1],
        updatedAt = System.currentTimeMillis(),
      )
    )
  }
  val latestSave by rememberUpdatedState(::saveProgress)

  LaunchedEffect(Unit) {
    while (true) {
      delay(PROGRESS_SAVE_INTERVAL_MS)
      latestSave()
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { latestSave() }
  DisposableEffect(Unit) { onDispose { latestSave() } }

  fun playEpisode(episode: Episode) {
    saveProgress()
    replace(PlayerRoute(movie.slug, episode.slug, targetServer.serverName, 0.0, movie.sourceId?.id))
  }

  val view = LocalView.current
  DisposableEffect(view) {
    view.keepScreenOn = true
    onDispose { view.keepScreenOn = false }
  }

  fun reportProgress(current: Double, duration: Double) {
    position[0] = current
    position[1] = duration
  }

  fun leave() {
    saveProgress()
    back()
  }

  if (streamUrl.isEmpty()) {
    EmbedPlayer(
      embedUrl = embedUrl,
      referer = embedReferer(movie.sourceId),
      // The page draws its own controls and cannot host the resume question, so it resumes at once.
      startPosition = savedProgress?.positionSeconds ?: route.startPosition,
      // The embed player reports only once the film plays from the resume point.
      onProgress = { current, duration ->
        reportProgress(current, duration)
        playbackStarted = true
      },
      onBack = ::leave,
    )
    return
  }

  TvMoviePlayer(
    sourceUrl = streamUrl,
    posterUrl = sizedImageUrl(movie.posterUrl, BACKDROP_IMAGE_WIDTH, BACKDROP_IMAGE_QUALITY),
    title = movie.title,
    subtitle = listOfNotNull(
      if (movie.type == MovieType.SERIES) episodeLabel(targetEpisode.name).replaceFirstChar { it.uppercase() } else null,
      targetServer.serverName.ifEmpty { null },
      movie.sourceId?.label,
    ).joinToString(" · "),
    initialPosition = route.startPosition,
    savedProgress = savedProgress,
    episodes = targetServer.episodes,
    currentEpisodeSlug = targetEpisode.slug,
    subtitleTracks = subtitleTracks,
    nextEpisodeTitle = nextEpisode?.name,
    onNextEpisode = nextEpisode?.let { { playEpisode(it) } },
    onSelectEpisode = ::playEpisode,
    onProgress = ::reportProgress,
    onPlaybackStarted = { playbackStarted = true },
    onBack = ::leave,
  )
}

private enum class Panel { SPEED, EPISODES, SUBTITLES }

private enum class FocusZone { SEEK_BAR, CONTROL_BUTTONS, OTHER }

/** Vietnamese first: the app's audience, and the track VSMov's own player opens with. */
private fun defaultSubtitle(tracks: List<SubtitleTrack>) = tracks.firstOrNull { it.language == "vie" } ?: tracks.firstOrNull()

@OptIn(UnstableApi::class)
@Composable
private fun TvMoviePlayer(
  sourceUrl: String,
  posterUrl: String,
  title: String,
  subtitle: String?,
  initialPosition: Double,
  savedProgress: WatchProgress?,
  episodes: List<Episode>,
  currentEpisodeSlug: String,
  subtitleTracks: List<SubtitleTrack>,
  nextEpisodeTitle: String?,
  onNextEpisode: (() -> Unit)?,
  onSelectEpisode: (Episode) -> Unit,
  onProgress: (Double, Double) -> Unit,
  onPlaybackStarted: () -> Unit,
  onBack: () -> Unit,
) {
  val nextEpisodeName = nextEpisodeTitle?.let { episodeLabel(it).replaceFirstChar { c -> c.uppercase() } }
  val container = LocalAppContainer.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var resolvedStart by remember { mutableStateOf(if (savedProgress != null) null else initialPosition) }
  // Created behind the resume question too, so the stream is already loading when the viewer answers.
  val controller = remember(sourceUrl) {
    PlaybackController(context, container.playerHttp, sourceUrl, autoPlay = savedProgress == null).also {
      if (savedProgress == null && initialPosition > 0) it.startAt(initialPosition)
    }
  }
  DisposableEffect(controller) { onDispose { controller.release() } }

  // Audio must not carry on behind the launcher.
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (controller.isPlaying) controller.pause() }

  LaunchedEffect(controller) {
    while (true) {
      onProgress(controller.currentSeconds, controller.durationSeconds)
      delay(PROGRESS_TICK_MS)
    }
  }

  val focus = remember { ControlFocus() }
  var controlsVisible by remember { mutableStateOf(false) }
  var openPanel by remember { mutableStateOf<Panel?>(null) }
  var closedPanel by remember { mutableStateOf<Panel?>(null) }
  var focusZone by remember { mutableStateOf(FocusZone.SEEK_BAR) }
  var activity by remember { mutableIntStateOf(0) }
  var speed by remember { mutableStateOf(1f) }
  // Null until the viewer picks: tracks arriving after playback started still get the default.
  var chosenSubtitle by remember { mutableStateOf<SubtitleTrack?>(null) }
  var subtitleChosen by remember { mutableStateOf(false) }
  val selectedSubtitle = if (subtitleChosen) chosenSubtitle else defaultSubtitle(subtitleTracks)
  val subtitleCues by produceState<List<SubtitleCue>?>(null, selectedSubtitle?.url) {
    val url = selectedSubtitle?.url
    value = if (url == null) null else tryOrNull { container.movies.subtitleCues(url) }
  }
  val styleIds by container.session.subtitleStyle.collectAsState()
  val subtitleStyle = styleIds.resolve()

  fun keepAlive() {
    activity++
  }

  val seek = remember(controller) {
    SeekController(scope, { controller.currentSeconds }, { controller.durationSeconds }, controller::seek, ::keepAlive)
  }

  fun showControls() {
    seek.endHold()
    controlsVisible = true
    keepAlive()
  }

  fun hideControls() {
    controlsVisible = false
    if (focusZone == FocusZone.CONTROL_BUTTONS) focus.seekBar.requestFocusIfAttached()
  }

  fun closePanel() {
    closedPanel = openPanel
    openPanel = null
    showControls()
  }

  LaunchedEffect(speed) { controller.setSpeed(speed) }

  // Auto-hide restarts on every activity; it never runs while paused or with a panel open.
  LaunchedEffect(controlsVisible, controller.isPlaying, openPanel, activity) {
    if (controlsVisible && controller.isPlaying && openPanel == null) {
      delay(CONTROLS_AUTO_HIDE_MS)
      hideControls()
    }
  }

  // Controls open with focus on the seek bar; a closing panel hands focus back to the button that opened it.
  LaunchedEffect(controlsVisible, openPanel) {
    if (!controlsVisible || openPanel != null) return@LaunchedEffect
    val target = when (closedPanel) {
      Panel.SPEED -> focus.speed
      Panel.SUBTITLES -> focus.subtitles
      Panel.EPISODES -> focus.episodes
      null -> focus.seekBar
    }
    closedPanel = null
    target.requestFocusIfAttached()
  }

  // Next-episode countdown: over the last seconds of playback, and again after the end.
  var countdown by remember { mutableStateOf<Int?>(null) }
  var countdownCancelled by remember { mutableStateOf(false) }
  var autoPlayFired by remember { mutableStateOf(false) }
  val hasNext = AUTOPLAY_NEXT_EPISODE_ENABLED && onNextEpisode != null
  val latestNext by rememberUpdatedState(onNextEpisode)
  val state = controller.state
  fun playNextEpisode() {
    autoPlayFired = true
    countdown = null
    latestNext?.invoke()
  }
  LaunchedEffect(state, hasNext) {
    val playing = state == PlayerState.PLAYING || state == PlayerState.BUFFERING
    if (playing && hasNext) {
      while (!countdownCancelled && !autoPlayFired) {
        delay(1000)
        if (countdownCancelled || autoPlayFired) break
        val duration = controller.durationSeconds
        if (duration <= 0) continue
        val remaining = duration - controller.currentSeconds
        if (remaining <= AUTOPLAY_TRIGGER_SECONDS) {
          val seconds = ceil(remaining).toInt()
          countdown = maxOf(0, seconds)
          if (seconds <= 0) playNextEpisode()
        }
      }
    } else if (state == PlayerState.ENDED && hasNext && !countdownCancelled) {
      var remaining = AUTOPLAY_COUNTDOWN_SECONDS
      countdown = remaining
      while (remaining > 0) {
        delay(1000)
        if (countdownCancelled) {
          countdown = null
          return@LaunchedEffect
        }
        remaining--
        countdown = remaining
      }
      playNextEpisode()
    }
  }
  fun cancelCountdown() {
    countdownCancelled = true
    countdown = null
  }

  val playable = state == PlayerState.PLAYING || state == PlayerState.PAUSED || state == PlayerState.BUFFERING
  val isPlayable = state != PlayerState.ENDED && state != PlayerState.ERROR

  BackHandler {
    when {
      openPanel != null -> closePanel()
      // Controls left visible when playback ended are not drawn; Back leaves instead of hiding them.
      controlsVisible && isPlayable -> hideControls()
      else -> onBack()
    }
  }

  val resumeAt = resolvedStart
  if (resumeAt == null && savedProgress != null) {
    ResumeDialog(
      savedPosition = savedProgress.positionSeconds,
      savedDuration = savedProgress.durationSeconds,
      onResume = {
        resolvedStart = savedProgress.positionSeconds
        controller.startAt(savedProgress.positionSeconds)
        onPlaybackStarted()
      },
      onStartOver = {
        resolvedStart = 0.0
        controller.startAt(0.0)
        onPlaybackStarted()
      },
      onBack = onBack,
    )
    return
  }

  LaunchedEffect(Unit) { focus.seekBar.requestFocusIfAttached() }

  Box(
    Modifier
      .fillMaxSize()
      .background(Color.Black)
      .onPreviewKeyEvent { event ->
        val drivesPlayback = playable && openPanel == null && focusZone == FocusZone.SEEK_BAR
        val down = event.type == KeyEventType.KeyDown
        val repeat = event.nativeKeyEvent.repeatCount
        when (event.key.nativeKeyCode) {
          KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
            if (!drivesPlayback) {
              if (down) keepAlive()
              false
            } else {
              if (down && repeat == 0) {
                controller.togglePlayPause()
                if (!controlsVisible) showControls() else keepAlive()
              }
              true
            }
          }
          KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
            if (down && repeat == 0 && openPanel == null && playable) controller.togglePlayPause()
            true
          }
          KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
            val forward = event.key.nativeKeyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            if (!drivesPlayback) {
              if (down) keepAlive()
              // A hold can outlive the state that started it (the episode ends mid-hold); its release still stops the ramp.
              else if (seek.isHolding) seek.endHold()
              false
            } else {
              // A tap seeks one step; holding ramps until the key comes up.
              when {
                down && repeat == 0 -> {
                  if (!controlsVisible) showControls()
                  seek.seekBy(if (forward) SEEK_INTERVAL_SECONDS else -SEEK_INTERVAL_SECONDS)
                }
                down && repeat == 1 -> seek.startHold(forward)
                // A tap's key-up must not commit: that would end the coalescing window after every press.
                !down && seek.isHolding -> seek.endHold()
              }
              true
            }
          }
          KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
            when {
              openPanel != null -> false
              // The ended and error screens draw no control bar; their own buttons take the press.
              !isPlayable -> false
              !controlsVisible -> {
                // The first press only reveals the bar; focus does not move behind hidden buttons.
                if (down) showControls()
                true
              }
              else -> {
                if (down) keepAlive()
                false
              }
            }
          }
          else -> false
        }
      },
  ) {
    ContentFrame(player = controller.player, modifier = Modifier.fillMaxSize(), surfaceType = SURFACE_TYPE_SURFACE_VIEW, contentScale = ContentScale.Fit)

    if (state == PlayerState.LOADING) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AsyncImage(posterUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        Spinner()
      }
    }
    if (state == PlayerState.BUFFERING) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner() }
    }

    val cues = subtitleCues
    if (cues != null && isPlayable) {
      SubtitleOverlay(cues, { controller.currentSeconds }, subtitleStyle, raised = controlsVisible, preview = openPanel == Panel.SUBTITLES)
    }
    if (isPlayable && state != PlayerState.LOADING) PlayPauseFlash(controller.isPlaying)

    if (isPlayable) {
      ControlsOverlay(
        visible = controlsVisible,
        focus = focus,
        title = title,
        subtitle = subtitle,
        isPlaying = controller.isPlaying,
        speed = speed,
        clock = { PlaybackClock(controller.currentSeconds, controller.bufferedSeconds, controller.durationSeconds) },
        seekIndicator = seek.indicator,
        onSeekBarFocused = { if (it) focusZone = FocusZone.SEEK_BAR },
        onButtonFocused = { if (it) focusZone = FocusZone.CONTROL_BUTTONS },
        onPlayPause = controller::togglePlayPause,
        onRestart = controller::replay,
        onNextEpisode = onNextEpisode,
        onOpenEpisodes = if (episodes.size > 1) ({ openPanel = Panel.EPISODES }) else null,
        onOpenSpeed = { openPanel = Panel.SPEED },
        onOpenSubtitles = if (subtitleTracks.isNotEmpty()) ({ openPanel = Panel.SUBTITLES }) else null,
        episodePosition = episodes.indexOfFirst { it.slug == currentEpisodeSlug }.takeIf { it >= 0 }?.let { "${it + 1}/${episodes.size}" },
        subtitleLabel = selectedSubtitle?.label ?: "Tắt",
        nextEpisodeLabel = nextEpisodeName,
      )
    }

    val countdownSeconds = countdown
    if (countdownSeconds != null && isPlayable && openPanel == null) {
      NextEpisodeCard(
        episodeTitle = nextEpisodeName,
        countdownSeconds = countdownSeconds,
        totalSeconds = AUTOPLAY_COUNTDOWN_SECONDS,
        onPlayNow = { onNextEpisode?.invoke() },
        onCancel = ::cancelCountdown,
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 48.dp, bottom = 190.dp)
          .onFocusZone { focusZone = FocusZone.OTHER },
      )
    }

    PanelSlot(openPanel == Panel.SPEED, Modifier.align(Alignment.CenterEnd)) {
      SpeedPanel(speed) {
        speed = it
        closePanel()
      }
    }
    PanelSlot(openPanel == Panel.SUBTITLES, Modifier.align(Alignment.CenterEnd)) {
      SubtitlePanel(
        tracks = subtitleTracks,
        selectedTrack = selectedSubtitle,
        style = subtitleStyle,
        onSelectTrack = {
          chosenSubtitle = it
          subtitleChosen = true
          closePanel()
        },
        onStyleChange = { fontId, colorId, sizeId, positionId ->
          container.session.setSubtitleStyle(
            styleIds.copy(
              fontId = fontId ?: styleIds.fontId,
              colorId = colorId ?: styleIds.colorId,
              sizeId = sizeId ?: styleIds.sizeId,
              positionId = positionId ?: styleIds.positionId,
            )
          )
        },
      )
    }
    PanelSlot(openPanel == Panel.EPISODES && episodes.size > 1, Modifier.align(Alignment.CenterEnd)) {
      EpisodesPanel(episodes, currentEpisodeSlug, onSelectEpisode)
    }

    if (state == PlayerState.ERROR) PlayerErrorOverlay(controller.errorMessage, controller::retry, onBack)
    if (state == PlayerState.ENDED) {
      EndedOverlay(
        onReplay = controller::replay,
        onBack = onBack,
        onNextEpisode = onNextEpisode,
        nextEpisodeTitle = nextEpisodeName,
        posterUrl = posterUrl,
        countdownSeconds = countdown,
        onCancelCountdown = ::cancelCountdown,
      )
    }
  }
}

/** Panels are composed only while open: a hidden one would still sit in the D-pad search and swallow Right from the controls. */
@Composable
private fun PanelSlot(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
  AnimatedVisibility(
    visible = visible,
    modifier = modifier,
    enter = slideInHorizontally(tween(220)) { it },
    exit = slideOutHorizontally(tween(220)) { it },
  ) { content() }
}

private fun Modifier.onFocusZone(onFocused: () -> Unit) = onFocusChanged { if (it.hasFocus) onFocused() }
