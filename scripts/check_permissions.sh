#!/usr/bin/env bash
# Fails if the built APK requests any permission outside the small allow-list below.
# Dependencies can silently merge extra permissions into the manifest; this inspects the final APK.
set -euo pipefail

APK="${1:?usage: check_permissions.sh <apk>}"
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
AAPT2="$(ls "$SDK_ROOT"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -n 1)"
[ -x "$AAPT2" ] || { echo "aapt2 not found under $SDK_ROOT/build-tools" >&2; exit 2; }

PERMISSIONS="$("$AAPT2" dump permissions "$APK" | grep -E "^uses-permission" || true)"
echo "Permissions requested by $(basename "$APK"):"
echo "${PERMISSIONS:-  (none)}"

# TRANSMIT_IR: the infrared blaster (Sharp TV).
# INTERNET + ACCESS_LOCAL_NETWORK: ADB over the home Wi-Fi (Fire TV). No server on the internet is contacted.
# The last entry is AndroidX Core's signature-level permission scoped to this package; it protects
# non-exported dynamic receivers and grants no access to anything outside the app.
ALLOWED='android.permission.TRANSMIT_IR|android.permission.INTERNET|android.permission.ACCESS_NETWORK_STATE|android.permission.ACCESS_LOCAL_NETWORK|com\.siddu\.remote\.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
UNEXPECTED="$(echo "$PERMISSIONS" | grep -oE "name='[^']+'" | sed "s/name='//; s/'//" | grep -vxE "$ALLOWED" || true)"

if [ -n "$UNEXPECTED" ]; then
  echo "ERROR: unexpected permissions found:" >&2
  echo "$UNEXPECTED" >&2
  exit 1
fi
echo "OK: only the allow-listed permissions are requested."
