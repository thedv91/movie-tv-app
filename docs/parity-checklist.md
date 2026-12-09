# Parity checklist

One row per behaviour the React Native app (`movie-app`, 1.0.2) commits to, taken from
its `docs/decisions/`, `docs/features/tv-player.md` and `docs/GLOSSARY.md`. The
native app is done only when every row is checked or carries a reason.

Status values: `open`, `test` (an automated test covers it), `emu` (checked by hand on
the `MovieTV_1080p` Android TV emulator, API 33, 1920x1080), `tv` (checked on the
physical TV), `n/a` (with the reason; needs a native ADR when the RN mechanism does
not carry over).

## Data and sources

| # | Behaviour | Source of truth | Status |
| - | --------- | --------------- | ------ |
| D1 | Fallback chain KKPhim, VSMov, NguonC; a miss is a missing endpoint, a throw, or an empty result; empty from a reachable source beats an error | ADR 0005, `fromSources` | test |
| D2 | 8 s timeout per source client | ADR 0005, `src/lib/api.ts` | open |
| D3 | Viewer picks the lead source; default VSMov; persisted | ADR 0011, `useSourceStore` | test, emu |
| D4 | Every cache key includes the source; switching back reuses the earlier cache | ADR 0011 | open |
| D5 | Search asks the preferred source only, no fallback | ADR 0011 | open |
| D6 | Each source projected onto OPhim shapes; KKPhim swaps `thumb_url`/`poster_url`, maps `ongoing` to `updating`, prefixes `https://phimimg.com/` | `movieSources.ts`, `vsmovAdapter`, `nguoncAdapter` | test |
| D7 | VSMov `link_m3u8` derived from `link_embed` by string rewrite | ADR 0010, `toVsmovStreamUrl` | test |
| D8 | NguonC-only title browses but shows "Không tìm thấy nguồn phát" on play. Superseded: the native app plays it from its embed page, see the NguonC row under Deliberate deviations | ADR 0005 | n/a |
| D9 | HTML stripped from `content`; image URLs assembled in the transformer layer only | CLAUDE.md, `movieTransformer` | test |
| D10 | Cache freshness: featured and genre rows 5 min, genre and country lists 10 min, detail 5 min, search 2 min. The RN CLAUDE.md says 10 min for detail, but `useMovie` sets no `staleTime` and takes the 5 min default; the code wins | `src/hooks/api/movies.ts`, `src/app/_layout.tsx` | open |
| D11 | Home genre rows from `HOME_GENRE_SLUGS`, quick tiles from `HOME_QUICK_CATEGORIES`, list rows from `HOME_LIST_ROWS` | `src/lib/constants.ts` | emu |
| D12 | Images resized through wsrv.nl (cards 320, backdrop 1280), hosts in `IMAGE_PROXY_BLOCKED_HOSTS` through Photon with the source query string stripped and `ssl=1` | ADR 0003, 0008, `sizedImageUrl` | open |

## Profiles and progress

| # | Behaviour | Source of truth | Status |
| - | --------- | --------------- | ------ |
| P1 | Three seed profiles on first launch; a default active profile picked at startup | `LocalProfileStore`, `BootstrapProvider` | test |
| P2 | Progress saved every 10 s, never from the playback tick | tv-player.md, `PROGRESS_SAVE_INTERVAL_MS` | emu |
| P3 | Progress records its source; Continue Watching and resume reopen on that source; records without a source use the preferred one | ADR 0012 | open |
| P4 | "In progress" excludes records past `COMPLETION_THRESHOLD`; unknown duration counts as in progress; newest first | `LocalProgressStore.getInProgressMovies` | test |
| P5 | MovieCard progress bar shows the most recent record for the movie id | ADR 0012 | open |
| P6 | Every stored value from 1.0.2 survives install-over | `docs/migration/mmkv-layout.md` | test |

## Player

| # | Behaviour | Source of truth | Status |
| - | --------- | --------------- | ------ |
| L1 | Any D-pad press reveals the control bar; scrubber focused when it appears | ADR 0001 | emu |
| L2 | Two focus zones: seek bar (Left/Right seek, OK play/pause) and buttons (native focus) | ADR 0007 | emu |
| L3 | Taps coalesce into one seek after `SEEK_COMMIT_DEBOUNCE_MS`; hold ramps through `SEEK_ACCEL_TIERS` and commits on release | ADR 0001, `useTVSeekController` | emu |
| L4 | Every interaction resets `CONTROLS_AUTO_HIDE_MS` | ADR 0001 | open |
| L5 | Back dismisses first: panel, then controls, then exit | ADR 0001, `useTVRemoteHandler` | emu |
| L6 | Side panels (episodes, speed, subtitles) trap focus while open and return focus to the opening button on close | ADR 0007 | emu |
| L7 | Seek bar Down always goes to the play button | ADR 0007 | open |
| L8 | Start position and initial play state applied once per source load, again after retry | tv-player.md (`hasAppliedLoadRef`) | open |
| L9 | Resume dialog for a saved position | `TVResumeDialog` | emu |
| L10 | Next-episode countdown in the closing seconds and after the end; ended overlay | `useAutoPlayCountdown`, `TVEndedOverlay`, `TVNextEpisodeCard` | emu (countdown and autoplay into the next episode; ended overlay not seen) |
| L11 | Episode changes forward the `source` param | tv-player.md, ADR 0012 | open |
| L12 | Playback speed panel | `TVSpeedPanel` | open |
| L13 | Play/pause flash | `TVPlayPauseFlash` | open |
| L14 | VSMov soft subtitles read from the embed page; a page of unexpected shape yields no tracks and the video still plays | ADR 0010, `fetchVsmovSubtitles` | test, emu |
| L15 | Subtitle parser accepts WebVTT and SubRip in files named `.vtt`, `.` or `,` before milliseconds | ADR 0010, `parseSubtitleCues` | test |
| L16 | Vietnamese selected by default; panel switches Off and each track | ADR 0010 | open |
| L17 | Subtitle style (font, colour, size, position) steps on OK, persisted once for all titles, sample text shown while the panel is open | tv-player.md, `useSubtitleStyleStore` | open |
| L18 | Five embedded fonts at weight 600 plus system Roboto and Roboto Condensed, each with full Vietnamese coverage | ADR 0013 | open |
| L19 | Subtitles sit at least `SUBTITLE_BOTTOM_WITH_CONTROLS` (180) from the bottom while controls show | tv-player.md | open |
| L20 | Screen kept awake during playback | `expo-keep-awake` | open |

## Screens and shell

| # | Behaviour | Source of truth | Status |
| - | --------- | --------------- | ------ |
| S1 | Drawer with Home, Search, Profile | `src/app/(drawer)` | open |
| S2 | Home: header with source switcher, hero carousel, quick category tiles, Continue Watching, list rows, genre rows; vertical virtualisation never lands focus on an unrendered row | ADR 0002, `index.tsx` | emu |
| S3 | Detail screen | `src/app/movie/[slug].tsx` | emu |
| S4 | List screen and filter screen | `list/[type].tsx`, `filter.tsx` | emu |
| S5 | Search: on-screen keyboard; mic key only when recognition is available, inside the grid; `vi-VN` interim results; final transcript submitted at 2+ characters | ADR 0006 | emu (keyboard only; voice not tried) |
| S6 | `RECORD_AUDIO` and `<queries>` for katniss and googlequicksearchbox | ADR 0006 | open |
| S7 | Full-screen splash from `splash_tv.png`, no animated icon on Android 12+ | ADR 0004 | open |
| S8 | Brand accent `#FCC01B` with `#141414` text on it, one token | ADR 0009 | emu |
| S9 | Error and skeleton states | `ErrorState`, `Skeleton*` | emu |
| S10 | Leanback launcher entry, `com.movieapp.tv`, installs over 1.0.2 (same signing certificate) | app.json, `releases/app-release-1.0.2.apk` | open |

Rows still to extract: every remaining component in `src/components/tv/` (GenrePicker,
MasonryMovie, ProfileCard, FilterSelect, SourceSwitcher, HomeHeader) gets a row once
its behaviour is read.

## Deliberate deviations from the React Native build

Each one is a behaviour the native app changes on purpose. Anything not listed here
matches the RN build or is a bug.

| Behaviour | RN build | Native app | Why |
| --------- | -------- | ---------- | --- |
| Home genre row heading when VSMov returns an empty title | Blank heading | Label from `GENRE_LABELS`, else the slug | A row with no heading reads as a layout bug |
| Player screen while the movie detail loads | "Không tìm thấy nguồn phát" while the detail loads | Black screen until the detail arrives | The message is only true once the detail has no stream |
| Progress save while the resume dialog is open | The 10 s save runs while the dialog is open | No save until the viewer answers | A save from behind the dialog would overwrite the position the dialog offers |
| "Thử lại" on a playback error | Restarts from the start position | Restarts from the current position | The viewer loses no time to a network blip |
| App sent to the background | No explicit pause | Playback pauses on `ON_STOP` | Audio from a hidden player on a TV is a bug report |
| A failed background refetch | The error state can replace data already on screen | Data stays on screen | A transient network error does not blank a screen the viewer is reading |
| Hero backdrop blur on Android below 12 | Blurred | Not blurred | `Modifier.blur` needs API 31; the image still shows, darkened |
| A stored progress or profile record with a missing field or a null number | Read as it is; bad values flow into the UI | Left out of the app, kept in storage and written back on every save | A typed decode of one bad record would otherwise stop the app at launch |
| Movie card at rest, on every screen with cards (Home, Detail, List, Filter, Search) | Artwork with quality, language and rating badges, episode label and title on every card | Artwork, progress bar and, for a title in a chart the feed marks with `badges` (the Vietnam weekly charts), an accent "#N" badge; the other badges, episode label and title appear on the focused card | Measured on a Sony BRAVIA 2K (Android 9): the text on six cards cost about 200 ms in the frame a row scrolled into view, the artwork under 10 ms |
| Focus on a movie card | Grows (1.08) and gains a white border | White border only | Product choice for the Android TV build |
| A source API on a dead or parked domain | The request fails and the fallback chain moves to the next source | The same source is retried on each mirror listed in `movieSources` (only NguonC lists one, `nguonc.com/api`) before the chain moves on; the mirror that answered goes first on later calls until it fails, so a dead primary costs one 8 s timeout per request already in flight, and a source with every domain down costs 8 s per domain before the chain moves on | Vietnamese catalogues move domains often; a mirror keeps the viewer's chosen source instead of switching catalogues |
| NguonC playback | Its titles browse but cannot play | An episode with no direct stream opens the source's embed page full screen in a WebView (`EmbedPlayer`). The page is requested with `Referer: https://phim.nguonc.com/` (its host answers 403 without it), the app presses play once the page is ready, resumes at the saved position once the page's pre-roll ad ends, and saves progress from JW Player's position. The page also keeps its own resume point and may ask "Tiếp tục xem?" first; the D-pad answers it. The page draws its own controls: no episode panel, next-episode countdown, subtitles menu or speed menu, and its "Bỏ qua quảng cáo" button cannot take D-pad focus, so the app skips the pre-roll through JW's `skipAd()` (or a click on the button) as soon as JW marks it skippable; that skip has not been seen on a live ad, because the page locks playback when devtools attach | NguonC publishes embed pages only, and its playlist is encrypted inside the page, so ExoPlayer cannot attach to it. Checked on the `MovieTV_1080p` emulator (WebView 101); not yet checked on the Sony BRAVIA |
| Navigation shell (S1) | A drawer with Home, Search and Profile, and a Home header with filter, search and the source switcher | A left rail on Home, Xem nhiều (the chart page), Search, Filter and the list screens (Phim lẻ, Phim bộ, TV Shows): icons at rest, labels while it holds focus. Left from a row's first card opens it, Right returns to the card that was left. Its last item cycles the lead source through the enabled sources; the screen behind reloads while focus stays on the rail. Choosing an item replaces the top-level screen above Home instead of stacking it | One place for every top-level screen, reachable from any row with one key; the header covered rows scrolled beneath it |
| Home layout (S2) | Header, auto-advancing hero carousel, quick category tiles, then rows | No header, carousel or tiles. The top of Home shows the focused card's title, facts and synopsis over its landscape backdrop. One row per chart in the trending feed, in the feed's order (Vietnam series, Vietnam films, global, all time), sits under Continue Watching, each card behind its outlined chart number | The hero follows what the viewer is looking at instead of rotating on a timer; the tiles duplicate rail items |
| Back on Home | Opens the exit dialog | First Back moves focus to the rail; Back on the rail opens the exit dialog | Back from deep in a row returns to the navigation before it offers to quit |
| Profile picker (S1) | A Profile screen in the drawer switches between the seed profiles | No profile screen; the active profile stays the one stored at startup, and every stored profile survives install-over (P1, P6) | Product choice: one viewer per TV |
| Detail page back control | A "Quay lại" button next to the play button | A round icon-only back button (content description "Quay lại") in the top-left corner of the banner | Product choice for the Android TV build |
| Detail page layout (S3) | Banner with "Xem Tập 1" or "Xem Phim", genre chips, server buttons and episode chips | Full-bleed backdrop with the chart badge, country and genres, facts and synopsis. The main button follows the newest saved record on this source: no record plays the first episode, an unfinished one resumes it ("Tiếp tục tập 2 · còn 69 phút", no resume question) with a start-over button beside it, a finished one plays the next episode, a finished last episode or film starts again from the first. The page opens on the server that button plays from. Episodes are tiles in ranges of 12, marked "đang xem" or "đã xem" with a progress bar; a line names the source and server | Design canvas "Phim TV · Thiết kế tổng thể"; the button answers "where was I" without opening the player |
| List and filter screens (S4) | The list screen has no filters; the filter screen has its own layout | Both share one layout: heading, active filters and title count, chips for Thể loại, Quốc gia, Năm and Sắp xếp, and a 7-column grid. VSMov answers its list endpoints unfiltered whatever the parameters (checked with `curl` on `danh-sach/phim-le?category=bi-an`), so the chips change nothing while VSMov leads. A chip is tinted when the option it shows is not the default | Design canvas; one place to narrow any catalogue list |
| Search screen (S5) | Keyboard with the results grid beside it; a source switcher above the results | Same keyboard keys, routes and submit-on-search-key behaviour, drawn as smaller square keys. Before the first search the right side shows the trending feed's first chart. The source switcher is the rail's last item, as on the other top-level screens | Design canvas; the rail already cycles the source |
| Player controls (L1, L10) | Title and episode name on top, round icon buttons at the bottom; next-episode card with "Phát ngay" and "Hủy" | Title with episode, server and source on top, the wall clock and the time the episode ends at the current speed on the right. Pill buttons: play/pause, restart, "Tập 2/16", "Phụ đề" with the track, "Tốc độ 1×", and the next episode. The next-episode card shows the seconds left in a ring | Design canvas |
| Top 10 page | Not in the React Native build | "Xem nhiều" in the rail opens the Netflix charts: one tab per chart in the trending feed, switching on focus, the focused title described above a five-column grid of numbered cards, which scrolls under the description when a chart holds more than ten titles | Design canvas; the chart rows on Home show the same data |
| Up/Down and Back on the ended or error screen | Up/Down marks the hidden control bar visible, so the next Back only hides it | Up/Down moves focus between the screen's buttons; one Back leaves | No control bar is drawn there, so a Back spent hiding it does nothing visible |
