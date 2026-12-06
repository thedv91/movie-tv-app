package com.movieapp.tv.ui.player

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.movieapp.tv.data.source.parseEmbedVideoState
import kotlin.math.abs
import kotlinx.coroutines.delay

private const val VIDEO_POLL_MS = 1_000L

/*
 * Returns [position, duration, paused, inAd]. JW Player (NguonC) plays a VAST pre-roll in the
 * same page, so the film's time comes from its API and an ad break is flagged on its container;
 * a page without JW falls back to its <video> element. Written for old TV WebViews: no optional
 * chaining, no arrow functions.
 */
private const val READ_VIDEO_JS =
  "(function(){var c=document.querySelector('.jwplayer');if(window.jwplayer&&c&&jwplayer().getPosition){var p=jwplayer();" +
    "return [p.getPosition(),p.getDuration(),p.getState()!=='playing',c.className.indexOf('jw-flag-ads')>=0]}" +
    "var v=document.querySelector('video');return v?[v.currentTime,v.duration,v.paused,false]:null})()"

private const val PAUSE_VIDEO_JS =
  "(function(){if(window.jwplayer&&jwplayer().pause){jwplayer().pause()}var vs=document.querySelectorAll('video');for(var i=0;i<vs.length;i++)vs[i].pause()})()"

/**
 * The page waits for a click on its play button, which the D-pad cannot reach. JW's play() without
 * an argument toggles, so play(true) keeps a page that already started from being paused.
 */
private const val START_PLAYBACK_JS =
  "(function(){if(window.jwplayer&&jwplayer().play){jwplayer().play(true)}else{var v=document.querySelector('video');if(v&&v.paused)v.play()}})()"

/** A page busy with its own overlay (bot check, resume prompt) ignores play; it is asked again on later polls. */
private const val MAX_START_ATTEMPTS = 10

/** A seek JW drops while it buffers is sent again; after this many polls the film plays on from where it is. */
private const val MAX_SEEK_ATTEMPTS = 5

/** How close the read position must be to the resume point to count the seek as landed. */
private const val SEEK_TOLERANCE_SECONDS = 10.0

/**
 * Skips the pre-roll once the page itself offers it: JW marks its skip button `jw-skippable` when the
 * ad's skip offset has passed. The button cannot get D-pad focus, so the app presses it for the viewer,
 * through JW's API when the build has it and by clicking the button otherwise.
 */
private const val SKIP_AD_JS =
  "(function(){var b=document.querySelector('.jwplayer .jw-skip.jw-skippable');if(!b)return;" +
    "if(window.jwplayer&&jwplayer().skipAd){jwplayer().skipAd()}else{b.click()}})()"

/**
 * Once the D-pad moves, JW focuses its video layer (`.jw-media`, marked `jw-tab-focus`) and the
 * browser draws its focus ring around the whole video. Only the player loses it: the page's own
 * dialogs ("Tiếp tục xem?") mark the focused button with the same outline, and the viewer needs it.
 */
private const val HIDE_FOCUS_RING_JS =
  "(function(){if(document.getElementById('app-no-focus-ring'))return;var s=document.createElement('style');" +
    "s.id='app-no-focus-ring';s.textContent='.jwplayer:focus,.jwplayer .jw-media:focus{outline:none !important}';" +
    "(document.head||document.documentElement).appendChild(s)})()"

/** JW Player keeps its own state in step only when seeked through its API. */
private fun seekJs(seconds: Double) =
  "(function(){var t=$seconds;if(window.jwplayer&&jwplayer().seek){jwplayer().seek(t)}else{var v=document.querySelector('video');if(v)v.currentTime=t}})()"

/**
 * Plays a source's own embed page full screen, for episodes that publish no direct stream.
 * The page draws its own controls and takes the D-pad as keyboard input; this screen only
 * resumes at [startPosition], reports progress once the film plays, and leaves on Back.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbedPlayer(
  embedUrl: String,
  referer: String?,
  startPosition: Double,
  onProgress: (Double, Double) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val webView = remember(embedUrl) {
    val embedHost = Uri.parse(embedUrl).host
    WebView(context).apply {
      // AndroidView gives a view WRAP_CONTENT by default, and a WebView measured that way gives the
      // page a 0 px tall viewport: every "height: 100%" player collapses and the video plays unseen.
      layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
      setBackgroundColor(AndroidColor.BLACK)
      settings.javaScriptEnabled = true
      settings.domStorageEnabled = true
      settings.mediaPlaybackRequiresUserGesture = false
      webViewClient = object : WebViewClient() {
        // Ad scripts on embed pages send the whole page to another site. Frames inside the page,
        // such as the Cloudflare check, load from other hosts and must stay allowed.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
          request.isForMainFrame && request.url.host != embedHost
      }
      webChromeClient = WebChromeClient()
      loadUrl(embedUrl, referer?.let { mapOf("Referer" to it) }.orEmpty())
    }
  }
  DisposableEffect(webView) { onDispose { webView.destroy() } }

  // Audio must not carry on behind the launcher.
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
    webView.evaluateJavascript(PAUSE_VIDEO_JS, null)
    webView.onPause()
  }
  LifecycleEventEffect(Lifecycle.Event.ON_START) { webView.onResume() }

  val latestOnProgress by rememberUpdatedState(onProgress)
  LaunchedEffect(webView) {
    webView.requestFocus()
    var playing = false
    var startAttempts = 0
    var pendingSeek = startPosition.takeIf { it > 0 }
    var seekAttempts = 0
    while (true) {
      delay(VIDEO_POLL_MS)
      // Re-added whenever it is missing, so it survives the page reloading or rewriting itself
      // during its Cloudflare check.
      webView.evaluateJavascript(HIDE_FOCUS_RING_JS, null)
      webView.evaluateJavascript(READ_VIDEO_JS) { result ->
        val video = parseEmbedVideoState(result) ?: return@evaluateJavascript
        if (video.durationSeconds <= 0) return@evaluateJavascript
        // Asked only until something plays, so a pause the viewer makes later is left alone.
        if (!video.paused) playing = true
        if (!playing && startAttempts < MAX_START_ATTEMPTS) {
          webView.evaluateJavascript(START_PLAYBACK_JS, null)
          startAttempts++
          return@evaluateJavascript
        }
        if (video.inAd) {
          // Skipped whether or not the viewer paused it: during the pre-roll JW reports the film's
          // state, not the ad's, so a paused ad cannot be told from a playing one.
          webView.evaluateJavascript(SKIP_AD_JS, null)
          // The pre-roll owns the player until it ends; a seek sent during it is lost.
          return@evaluateJavascript
        }
        if (video.paused) return@evaluateJavascript
        val seekTo = pendingSeek
        if (seekTo != null) {
          if (abs(video.positionSeconds - seekTo) > SEEK_TOLERANCE_SECONDS && seekAttempts < MAX_SEEK_ATTEMPTS) {
            webView.evaluateJavascript(seekJs(seekTo), null)
            seekAttempts++
            return@evaluateJavascript
          }
          pendingSeek = null
        }
        // Reported only once the film plays from where it should, so neither the ad nor a read taken
        // before the resume seek lands overwrites the saved position.
        latestOnProgress(video.positionSeconds, video.durationSeconds)
      }
    }
  }

  BackHandler(onBack = onBack)
  AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
}
