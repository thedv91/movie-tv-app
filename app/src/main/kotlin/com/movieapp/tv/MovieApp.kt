package com.movieapp.tv

import android.app.Application
import androidx.compose.foundation.AndroidComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import coil3.SingletonImageLoader

class MovieApp : Application() {
  lateinit var container: AppContainer
    private set

  @OptIn(ExperimentalFoundationApi::class)
  override fun onCreate() {
    super.onCreate()
    // Applies to every lazy list in the app. With late-frame detection on, the prefetcher
    // requests a frame every vsync while it waits for a budget, so it never sees an idle frame
    // and never runs an item that takes longer than one frame, which a Home row does on TV
    // hardware. Off, a frame that draws nothing gives the prefetcher all the time it needs.
    AndroidComposeFoundationFlags.isPrefetchSchedulerLateFrameDetectionEnabled = false
    container = AppContainer(this)
    SingletonImageLoader.setSafe { container.imageLoader }
  }
}
