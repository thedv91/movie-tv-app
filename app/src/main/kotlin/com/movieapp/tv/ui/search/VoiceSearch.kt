package com.movieapp.tv.ui.search

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private const val VOICE_SEARCH_LANG = "vi-VN"

class VoiceSearchState(
  /** Read once: the keyboard lays out its focus grid with or without the mic. */
  val isAvailable: Boolean,
) {
  var isListening by mutableStateOf(false)
  var errorMessage by mutableStateOf<String?>(null)
  internal var onToggle: () -> Unit = {}

  fun toggle() = onToggle()
}

private fun errorMessageFor(code: Int): String? = when (code) {
  // Cancelled by us when the screen goes away; nothing to report.
  SpeechRecognizer.ERROR_CLIENT -> null
  SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Không nghe thấy gì. Hãy thử lại."
  SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Chưa cấp quyền micro cho ứng dụng."
  SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "Tìm kiếm giọng nói cần kết nối mạng."
  SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Thiết bị chưa hỗ trợ nhận dạng tiếng Việt."
  else -> "Không dùng được tìm kiếm giọng nói."
}

/**
 * Vietnamese speech recognition. Pressing the mic while listening stops and still
 * delivers what was heard; leaving the screen cancels and drops it.
 */
@Composable
fun rememberVoiceSearch(onInterim: (String) -> Unit, onFinal: (String) -> Unit): VoiceSearchState {
  val context = LocalContext.current
  val latestInterim by rememberUpdatedState(onInterim)
  val latestFinal by rememberUpdatedState(onFinal)
  val isAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }
  val recognizer = remember { if (isAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null }
  val voice = remember { VoiceSearchState(isAvailable) }

  fun start() {
    voice.errorMessage = null
    recognizer?.startListening(
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, VOICE_SEARCH_LANG)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
    )
  }

  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) start() else voice.errorMessage = errorMessageFor(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
  }
  voice.onToggle = {
    when {
      voice.isListening -> recognizer?.stopListening()
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> start()
      else -> permission.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  DisposableEffect(recognizer) {
    recognizer?.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) { voice.isListening = true }
      override fun onBeginningOfSpeech() {}
      override fun onRmsChanged(rmsdB: Float) {}
      override fun onBufferReceived(buffer: ByteArray?) {}
      override fun onEndOfSpeech() {}
      override fun onError(error: Int) {
        voice.isListening = false
        voice.errorMessage = errorMessageFor(error)
      }
      override fun onResults(results: Bundle?) {
        voice.isListening = false
        latestFinal(results.firstTranscript())
      }
      override fun onPartialResults(partialResults: Bundle?) {
        latestInterim(partialResults.firstTranscript())
      }
      override fun onEvent(eventType: Int, params: Bundle?) {}
    })
    onDispose {
      recognizer?.cancel()
      recognizer?.destroy()
    }
  }
  return voice
}

private fun Bundle?.firstTranscript(): String =
  this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
