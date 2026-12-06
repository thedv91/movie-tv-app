#!/usr/bin/env bash
# Frame times while the remote scrolls Home: RIGHT x COLS on each of ROWS rows, then
# DOWN. Reads per-frame timestamps from gfxinfo framestats (available for release
# builds, no debuggable flag needed) and prints frame-time percentiles and the share
# of frames over one 60 Hz vsync.
# Usage: dpad_frames.sh PACKAGE [COLS] [ROWS] [KEY_INTERVAL_S]
set -euo pipefail
PKG="$1"; COLS="${2:-30}"; ROWS="${3:-5}"; GAP="${4:-0.15}"
adb shell dumpsys gfxinfo "$PKG" reset >/dev/null
START=$(date +%s)
adb shell "for r in \$(seq 1 $ROWS); do for c in \$(seq 1 $COLS); do input keyevent 22; sleep $GAP; done; input keyevent 20; sleep $GAP; done"
echo "key script took $(( $(date +%s) - START )) s for $(( COLS * ROWS + ROWS )) presses"
adb shell dumpsys gfxinfo "$PKG" framestats | tr -d '\r' | awk -F',' '
  /^Flags,/ { for (i = 1; i <= NF; i++) { if ($i == "IntendedVsync") iv = i; if ($i == "FrameCompleted") fc = i }; inprof = 1; next }
  /---PROFILEDATA---/ { inprof = 0; next }
  inprof && $1 == "0" && iv && fc { d = ($fc - $iv) / 1e6; if (d > 0) printf "%.3f\n", d }' | sort -n | awk '
  { t[NR] = $1; if ($1 > 16.7) slow++ }
  END {
    n = NR
    if (n == 0) { print "no frames captured"; exit 1 }
    i99 = int(n * 0.99) + 1; if (i99 > n) i99 = n
    printf "frames=%d p50=%.1f p90=%.1f p99=%.1f max=%.1f ms over16.7=%.1f%%\n", n, t[int(n*0.5)+1], t[int(n*0.9)+1], t[i99], t[n], 100*slow/n
  }'
