#!/usr/bin/env bash
# Cold start as Android reports it: am start -W after force-stop. TotalTime is the time
# to the first frame (TTID). Works the same on the RN and the native build because it
# reads only what the system measures.
# Usage: cold_start.sh PACKAGE/ACTIVITY [RUNS]
set -euo pipefail
COMPONENT="$1"; RUNS="${2:-10}"
PKG="${COMPONENT%%/*}"
for i in $(seq 1 "$RUNS"); do
  adb shell am force-stop "$PKG"
  sleep 2
  adb shell am start-activity -W -S -n "$COMPONENT" | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}'
  sleep 8
done | sort -n | awk '{a[NR]=$1} END {printf "runs=%d median=%s min=%s max=%s ms\n", NR, (NR%2? a[(NR+1)/2] : (a[NR/2]+a[NR/2+1])/2), a[1], a[NR]}'
