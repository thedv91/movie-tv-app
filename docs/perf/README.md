# Performance baseline and comparison

The native app has to beat the React Native build `releases/app-release-1.0.2.apk` by
at least 5x on every metric below, and by 10x on the share of each metric the app
controls (the metric minus the network floor in `network-floor.md`). Both apps are
measured on the same physical TV, on the same network, by the same scripts.

## Fairness rule

Every end-of-metric signal must be observable the same way on both builds. 1.0.2 is
neither debuggable nor profileable, never calls `reportFullyDrawn` and has no test
tags, so the harness reads only what the system or the screen shows: `am start -W`,
`gfxinfo framestats`, Perfetto system traces, and screen captures. A marker that
exists only in the new app is not used for comparison. A metric that cannot be
observed equally on both builds is reported as unverified.

## Metrics

| # | Metric | Method | Script | Validated on 1.0.2 |
| - | ------ | ------ | ------ | ------------------ |
| M1 | Cold start to first frame (TTID) | `am start-activity -W -S`, TotalTime; 10 runs; median and range | `perf/harness/cold_start.sh` | no |
| M2 | Cold start to first Home row of posters visible (TTFD) | screen capture polled until the first row region stops changing; start is the launch intent | to write | no |
| M3 | Home D-pad scroll frame times, 30 cards x 5 rows | `gfxinfo framestats`, P50/P90/P99 and share over 16.7 ms | `perf/harness/dpad_frames.sh` | no |
| M4 | Cards shown before their image during M3 | screen recording of M3, frames with a placeholder counted | to write | no |
| M5 | OK on a card to detail fully drawn | screen capture polled until stable, after a scripted OK | to write | no |
| M6 | Play to first video frame (TTFF), network share split out | Perfetto trace (MediaCodec first output buffer) plus screen capture of the video region | to write | no |
| M7 | Key press to control overlay visible in the player | Perfetto input event to first frame with the overlay | to write | no |
| M8 | Memory PSS on Home after M3; APK size | `dumpsys meminfo`, file size | to write | no |

Startup percentiles over 10 runs are not meaningful (P99 of 10 samples is the
maximum), so startup reports median, minimum and maximum. Frame metrics report
percentiles.

## Before the first run

- `perf/harness/device_info.sh` records model, API level, ABIs, RAM, refresh rate and
  the signing certificate of whatever build is installed.
- Key pacing: `input keyevent` starts a process per press, so the real press interval
  is longer than the script's sleep. `dpad_frames.sh` prints the measured duration;
  both builds run the same script, so pacing is equal even when it is slow.
