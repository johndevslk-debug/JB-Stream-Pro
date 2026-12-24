#!/usr/bin/env bash
set -eu
pkg=com.jb.streampro.player.autosort.rc4
trap 'adb shell pm clear "$pkg" >/dev/null 2>&1 || true' EXIT
adb shell pm clear "$pkg" >/dev/null
if [[ -n "${QA_MAC:-}" ]]; then
  printf '%s\n%s\n' "${QA_URL:-https://new.gprod.co/stalker_portal/server/load.php}" "$QA_MAC" | adb shell -T "run-as $pkg sh -c 'umask 077; mkdir -p files; cat > files/qa-input'"
fi
unset QA_MAC QA_URL
log=$(mktemp)
adb shell am instrument -w -r -e class com.jb.streampro.CategorySyncRunTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "$log" 2>&1
adb exec-out run-as "$pkg" cat files/sync-counts.txt > sync-counts.txt
grep -F 'OK (1 test)' "$log"
rm -f "$log"
