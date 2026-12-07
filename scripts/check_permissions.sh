#!/usr/bin/env bash
# Fails if the built APK requests anything other than the single permission Siddu Remote needs.
# Dependencies can silently merge extra permissions into the manifest; this inspects the final APK.
set -euo pipefail

APK="${1:?usage: check_permissions.sh <apk>}"
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
AAPT2="$(ls "$SDK_ROOT"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -n 1)"
[ -x "$AAPT2" ] || { echo "aapt2 not found under $SDK_ROOT/build-tools" >&2; exit 2; }

PERMISSIONS="$("$AAPT2" dump permissions "$APK" | grep -E "^uses-permission" || true)"
echo "Permissions requested by $(basename "$APK"):"
echo "${PERMISSIONS:-  (none)}"

# Every permission name found in the APK must be on the allow-list.
ALLOWED='android.permission.TRANSMIT_IR'
UNEXPECTED="$(echo "$PERMISSIONS" | grep -oE "name='[^']+'" | sed "s/name='//; s/'//" | grep -vxE "$ALLOWED" || true)"

if [ -n "$UNEXPECTED" ]; then
  echo "ERROR: unexpected permissions found:" >&2
  echo "$UNEXPECTED" >&2
  exit 1
fi
if echo "$PERMISSIONS" | grep -q "android.permission.INTERNET"; then
  echo "ERROR: INTERNET permission present" >&2
  exit 1
fi
echo "OK: only TRANSMIT_IR is requested; no INTERNET permission."
