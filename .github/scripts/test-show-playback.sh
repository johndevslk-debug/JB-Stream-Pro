#!/usr/bin/env bash
set -euo pipefail
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.jb.streampro.ShowProbeTest \
  com.jb.streampro.showqa093.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/show-test.txt"
grep -F 'OK (1 test)' "$RUNNER_TEMP/show-test.txt"
