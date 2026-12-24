#!/usr/bin/env bash
set -eu
pkg=com.jb.streampro.player.autosort.rc4
trap 'adb shell pm clear "$pkg" >/dev/null 2>&1 || true' EXIT
adb shell pm clear "$pkg" >/dev/null
target=http://new.gprod.co/stalker_portal/server/load.php
if [[ "${QA_URL:-}" == "$target" ]]; then
  echo 'prior_config=already_http_exact sync=skipped_after_denial' > sync-counts.txt
  exit 0
fi
if [[ -z "${QA_MAC:-}" ]]; then
  echo 'sync=missing_test_identity' > sync-counts.txt
  exit 1
fi
if [[ -n "${QA_MAC:-}" ]]; then
  printf '%s\n%s\n' "$target" "$QA_MAC" | adb shell -T "run-as $pkg sh -c 'umask 077; mkdir -p files; cat > files/qa-input'"
fi
unset QA_MAC QA_URL
log=$(mktemp)
adb shell am instrument -w -r -e class com.jb.streampro.CategorySyncRunTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "$log" 2>&1
adb exec-out run-as "$pkg" cat files/sync-counts.txt > sync-counts.txt
grep -F 'OK (1 test)' "$log"
rm -f "$log"
