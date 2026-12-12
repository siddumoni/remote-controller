#!/usr/bin/env bash
# Runs inside the emulator: installs the debug APK and captures the real screens.
set -euo pipefail
out="${1:-shots}"; apk="$2"
mkdir -p "$out"
adb install -r "$apk"
adb shell pm grant com.siddu.remote android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell am start -n com.siddu.remote/.MainActivity
sleep 6
adb exec-out screencap -p > "$out/1-sharp-tv.png"
adb shell input swipe 900 1200 150 1200 250
sleep 3
adb exec-out screencap -p > "$out/2-fire-tv.png"
