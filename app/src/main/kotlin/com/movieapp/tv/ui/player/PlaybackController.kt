package com.movieapp.tv.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import okhttp3.OkHttpClient

enum class PlayerState { LOADING, BUFFERING, PLAYING, PAUSED, ENDED, ERROR }

/**
 * Wraps one ExoPlayer for one stream. Compose reads [state] and [isPlaying]; playback
 * time is read from the player on demand, so position ticks never recompose the tree.
 */
@OptIn(UnstableApi::class)
class PlaybackController(context: Context, http: OkHttpClient, private val sourceUrl: String, autoPlay: Boolean) {
  val player: ExoPlayer = ExoPlayer.Builder(context)
    .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(http)))
    .build()

  var state by mutableStateOf(PlayerState.LOADING)
    private set
  var isPlaying by mutableStateOf(autoPlay)
    private set
  var errorMessage by mutableStateOf<String?>(null)
    private set

  val currentSeconds: Double get() = player.currentPosition / 1000.0
  val bufferedSeconds: Double get() = player.bufferedPosition / 1000.0
  val durationSeconds: Double get() = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }?.div(1000.0) ?: 0.0

  init {
    player.addListener(object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
          Player.STATE_BUFFERING -> if (state == PlayerState.PLAYING) state = PlayerState.BUFFERING
          Player.STATE_READY -> if (state == PlayerState.LOADING || state == PlayerState.BUFFERING) {
            state = if (isPlaying) PlayerState.PLAYING else PlayerState.PAUSED
          }
          Player.STATE_ENDED -> {
            isPlaying = false
            state = PlayerState.ENDED
          }
          Player.STATE_IDLE -> Unit
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        state = PlayerState.ERROR
        errorMessage = error.message ?: "Video playback error"
      }
    })
    player.setMediaItem(MediaItem.fromUri(sourceUrl))
    player.playWhenReady = autoPlay
    player.prepare()
  }

  fun play() {
    isPlaying = true
    player.play()
    if (state != PlayerState.LOADING) state = PlayerState.PLAYING
  }

  fun pause() {
    isPlaying = false
    player.pause()
    if (state != PlayerState.LOADING) state = PlayerState.PAUSED
  }

  fun togglePlayPause() = if (isPlaying) pause() else play()

  /** Clamped to the known duration, as the React Native player did. */
  fun seek(positionSeconds: Double) {
    val clamped = positionSeconds.coerceIn(0.0, durationSeconds)
    player.seekTo((clamped * 1000).toLong())
  }

  /** Starts from a resume point; the duration may not be known yet, so this is not clamped. */
  fun startAt(positionSeconds: Double) {
    if (positionSeconds > 0) player.seekTo((positionSeconds * 1000).toLong())
    play()
  }

  fun retry() {
    errorMessage = null
    state = PlayerState.LOADING
    isPlaying = true
    player.setMediaItem(MediaItem.fromUri(sourceUrl), player.currentPosition)
    player.playWhenReady = true
    player.prepare()
  }

  fun replay() {
    player.seekTo(0)
    isPlaying = true
    player.play()
    state = PlayerState.PLAYING
  }

  fun setSpeed(speed: Float) = player.setPlaybackSpeed(speed)

  fun release() = player.release()
}
