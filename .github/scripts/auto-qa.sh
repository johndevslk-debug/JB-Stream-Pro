#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-results
pkg=com.jb.streampro
collect() {
  adb logcat -d -v threadtime > qa-results/logcat.txt || true
  adb logcat -b crash -d > qa-results/crashes.txt || true
  adb shell dumpsys meminfo "$pkg" > qa-results/memory.txt || true
  adb shell dumpsys gfxinfo "$pkg" > qa-results/graphics.txt || true
  adb shell wm size > qa-results/display.txt || true
  adb shell wm density >> qa-results/display.txt || true
  adb exec-out screencap -p > qa-results/final-screen.png || true
  adb exec-out run-as "$pkg" tar -C files/autoqa -cf - . > qa-results/screenshots.tar 2>/dev/null || true
  mkdir -p qa-results/screenshots
  tar -xf qa-results/screenshots.tar -C qa-results/screenshots 2>/dev/null || true
}
server_pid=''
trap 'collect; if [ -n "$server_pid" ]; then kill "$server_pid" 2>/dev/null || true; fi' EXIT
mkdir -p /tmp/jb-qa-fixture
ffmpeg -hide_banner -loglevel error -y -f lavfi -i testsrc2=size=640x360:rate=24 -t 12 -c:v libx264 -pix_fmt yuv420p -movflags +faststart /tmp/jb-qa-fixture/test.mp4
python3 -m http.server 8765 --bind 0.0.0.0 --directory /tmp/jb-qa-fixture > qa-results/fixture-server.txt 2>&1 &
server_pid=$!
sleep 1
adb logcat -c
adb shell input keyevent 82
case "$1" in
  phone-portrait) adb shell wm size 1080x2340; adb shell wm density 420; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 0 ;;
  phone-landscape) adb shell wm size 2340x1080; adb shell wm density 420; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 0; adb shell cmd window user-rotation lock 0 ;;
  tv-1080p) adb shell wm size 1920x1080; adb shell wm density 240 ;;
  tv-4k) adb shell wm size 3840x2160; adb shell wm density 480 ;;
esac
sleep 3
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell pm clear "$pkg"
adb shell am instrument -w -r -e device "$1" -e class com.jb.streampro.PearlSmokeTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee qa-results/instrumentation.txt
grep -Eq 'OK \(1 test\)' qa-results/instrumentation.txt
if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' qa-results/instrumentation.txt; then exit 1; fi
