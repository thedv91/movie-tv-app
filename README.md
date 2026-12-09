# Chuối Phim

An Android TV app for browsing and watching movies and series from Vietnamese catalogues, driven entirely by the remote's D-pad. It is written in Kotlin with Jetpack Compose for TV and replaces the React Native build of the same app.

![Home screen: the focused title's details above the weekly Top 10 series row](docs/images/home.webp)

## What it does

- Home shows the focused card's title, facts and synopsis over its backdrop. Below it are Continue Watching, one row per Netflix chart in the trending feed, recent updates and genre rows.
- The left rail opens Search, Home, Xem nhiều (Top 10), Phim lẻ, Phim bộ, TV Shows and Bộ lọc. Its last item switches the lead source.
- The detail page's main button resumes an unfinished episode or plays the next one, based on saved progress.
- The player has subtitles with adjustable font, colour, size and position, playback speed, an episode panel and a next-episode countdown.
- Search uses an on-screen keyboard, plus Vietnamese voice input on devices that have a speech recognition service.

## Sources

| Source | Playback |
| ------ | -------- |
| KKPhim | HLS stream in ExoPlayer |
| VSMov (default) | HLS stream derived from the embed URL, in ExoPlayer, with soft subtitles |
| NguonC | Embed page in a WebView, with the page's own controls |

The lead source answers first. If it lacks the endpoint, fails or returns nothing, the app tries the others in order. Search asks the lead source only. The chain is defined in [`MovieSource.kt`](app/src/main/kotlin/com/movieapp/tv/data/source/MovieSource.kt).

The chart rows read `trending.json` from [thedv91/movie-trending](https://github.com/thedv91/movie-trending), which is generated from Netflix's Top 10 data: the weekly charts for Vietnam, the weekly global chart and the all-time most popular titles. The feed's `lists` array decides which charts the app shows and in what order, on Home, on the Xem nhiều page and in Search, so adding or removing a chart needs no app release.

## Build and run

You need JDK 17 or newer, the Android SDK platform set as `compileSdk` in [`app/build.gradle.kts`](app/build.gradle.kts), and an Android TV device or emulator on Android 7.0 (API 24) or later. No API keys are required.

```bash
./gradlew :app:installDebug          # build and install on the connected device
./gradlew :app:testDebugUnitTest     # unit tests
./gradlew :app:assembleRelease       # minified APK in app/build/outputs/apk/release
```

With more than one device connected, set `ANDROID_SERIAL` to choose the install target.

Release builds are signed with `app/debug.keystore` on purpose. The React Native build used the same certificate, and Android refuses to install over it, keeping the viewer's data, with any other key.

To regenerate the Baseline Profile that ships in the release APK, connect a device on API 33 or later (API 28 if rooted) and run `./gradlew :app:generateBaselineProfile`.

## Project layout

| Path | Contents |
| ---- | -------- |
| `app/src/main/kotlin/com/movieapp/tv/data` | Source adapters, query cache, MMKV storage, subtitle parser, trending feed |
| `app/src/main/kotlin/com/movieapp/tv/domain` | Models shared by every source |
| `app/src/main/kotlin/com/movieapp/tv/ui` | One package per screen, plus shared components and theme |
| `baselineprofile` | Baseline Profile generator and startup benchmark |
| `fixtures/source-responses` | Recorded API responses used by the adapter tests |
| `perf/harness` | Scripts that measure cold start and D-pad frame times over `adb` |

Main libraries: Compose for TV (`tv-material`), Navigation 3, Media3 ExoPlayer, Coil, OkHttp, kotlinx.serialization and MMKV. Versions are in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Documentation

- [Parity checklist](docs/parity-checklist.md): behaviour carried over from the React Native build, and the deliberate differences
- [MMKV layout](docs/migration/mmkv-layout.md): the stored data the app must keep reading after an install-over
- [Performance](docs/perf/README.md): metrics, targets and how they are measured
- [Source fixtures](fixtures/source-responses/README.md): what each recording covers
