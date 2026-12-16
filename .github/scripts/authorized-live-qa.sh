#!/usr/bin/env bash
set -euo pipefail
mkdir -p live-qa-results
pkg=com.jb.streampro
if [ -z "${IPTV_PORTAL_URL:-}" ] || [ -z "${IPTV_MAC_ID:-}" ]; then
  echo 'Missing one or both GitHub Actions secrets.' > live-qa-results/status.txt
  exit 1
fi
cleanup() {
  adb shell am force-stop "$pkg" >/dev/null 2>&1 || true
  adb shell run-as "$pkg" rm -f files/live-qa-input >/dev/null 2>&1 || true
  adb exec-out run-as "$pkg" cat files/live-qa-report.txt > live-qa-results/report.txt 2>/dev/null || true
  adb shell pm clear "$pkg" >/dev/null 2>&1 || true
}
trap cleanup EXIT
adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
adb shell pm clear "$pkg" >/dev/null
printf '%s\n%s\n' "$IPTV_PORTAL_URL" "$IPTV_MAC_ID" | adb shell -T "run-as $pkg sh -c 'mkdir -p files; umask 077; cat > files/live-qa-input'"
unset IPTV_PORTAL_URL IPTV_MAC_ID
# Do not print or upload unfiltered instrumentation or logcat output.
raw=$(mktemp)
if adb shell am instrument -w -r -e class com.jb.streampro.AuthorizedLiveTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "$raw" 2>&1 && grep -Eq 'OK \(1 test\)' "$raw"; then
  echo 'Instrumented provider test passed.' > live-qa-results/status.txt
  rm -f "$raw"
else
  echo 'Instrumented provider test failed. Consult sanitized report.' > live-qa-results/status.txt
  rm -f "$raw"
  exit 1
fi
