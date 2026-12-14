#!/usr/bin/env bash
# Runs inside the emulator: installs the debug APK and captures the real screens.
set -euo pipefail
out="${1:-shots}"; apk="$2"
mkdir -p "$out"
adb install -r "$apk"
adb shell wm size 1080x2400
adb shell wm density 420
adb shell am start -n com.siddu.remote/.MainActivity
sleep 6
adb exec-out screencap -p > "$out/1-sharp-tv.png"
adb shell input tap 780 305   # "Fire TV (Wi-Fi)" tab
sleep 3
adb exec-out screencap -p > "$out/2-fire-tv.png"
adb shell input swipe 540 1600 540 500 300
sleep 2
adb exec-out screencap -p > "$out/3-fire-tv-scrolled.png"
