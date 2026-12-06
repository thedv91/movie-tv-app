#!/usr/bin/env bash
# Prints the facts that decide minSdk, ABI and which metrics exist on this TV.
set -euo pipefail
PKG="${1:-com.movieapp.tv}"
adb get-state >/dev/null
echo "model:    $(adb shell getprop ro.product.model)"
echo "android:  $(adb shell getprop ro.build.version.release) (API $(adb shell getprop ro.build.version.sdk))"
echo "abi list: $(adb shell getprop ro.product.cpu.abilist)"
echo "ram:      $(adb shell cat /proc/meminfo | head -1)"
echo "display:  $(adb shell wm size | tail -1), $(adb shell dumpsys display | grep -m1 -oE 'fps=[0-9.]+' || echo 'fps unknown')"
echo "curl:     $(adb shell 'command -v curl || echo none')"
echo "wget:     $(adb shell 'command -v wget || echo none')"
if adb shell pm path "$PKG" >/dev/null 2>&1; then
  echo "installed $PKG: $(adb shell dumpsys package "$PKG" | grep -m1 -E 'versionName')"
  adb shell dumpsys package "$PKG" | grep -m1 -E 'flags=\[' || true
  APK=$(adb shell pm path "$PKG" | head -1 | cut -d: -f2 | tr -d '\r')
  adb pull "$APK" /tmp/installed-"$PKG".apk >/dev/null
  echo "signer:   $("${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/37.0.0/apksigner verify --print-certs /tmp/installed-"$PKG".apk | grep -m1 'SHA-256')"
else
  echo "$PKG not installed"
fi
