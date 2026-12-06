package com.movieapp.tv

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.movieapp.tv.data.MovieRepository
import com.movieapp.tv.data.cache.QueryCache
import com.movieapp.tv.data.source.HttpJson
import com.movieapp.tv.data.source.movieSources
import com.movieapp.tv.data.store.MmkvStore
import com.movieapp.tv.data.store.UserDataStore
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

/** Id of the MMKV instance holding persisted query answers; the user data stays in the default instance. */
private const val QUERY_CACHE_MMKV_ID = "query-cache"

/** Single place where long-lived objects are created; screens receive them from here. */
class AppContainer(context: Context) {
  val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  private val okHttp = OkHttpClient.Builder().build()

  init {
    // Roots MMKV at filesDir/mmkv, where react-native-mmkv kept the 1.0.2 data.
    MMKV.initialize(context)
  }

  val http = HttpJson(okHttp)
  val session = Session(UserDataStore(MmkvStore(MMKV.defaultMMKV())))
  val queryCache = QueryCache(MmkvStore(MMKV.mmkvWithID(QUERY_CACHE_MMKV_ID)), appScope)
  val movies = MovieRepository(movieSources(http), queryCache, http)

  /** Shares OkHttp's connection pool with the API calls; asks for WebP, which Photon only sends when requested. */
  val imageLoader: ImageLoader = ImageLoader.Builder(context)
    .components {
      add(
        OkHttpNetworkFetcherFactory(
          callFactory = {
            okHttp.newBuilder()
              .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("Accept", "image/webp,image/*;q=0.8").build()) }
              .build()
          }
        )
      )
    }
    .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
    .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("images")).maxSizeBytes(128L * 1024 * 1024).build() }
    .build()

  val playerHttp: OkHttpClient get() = okHttp

  val continueWatching = ContinueWatching(session, movies, appScope)
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer is provided by MainActivity") }
