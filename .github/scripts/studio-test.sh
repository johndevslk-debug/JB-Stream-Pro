set -eu
mkdir -p studio
adb shell wm size 1080x2340
adb shell wm density 440
adb shell settings put system accelerometer_rotation 0
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
pkg=com.jb.streampro.player.autosort.rc6
for rot in 0 1; do
  adb shell wm user-rotation lock 0
  if [ "$rot" = "1" ]; then
    adb shell wm size 1920x1080
    adb shell wm density 320
  fi
  sleep 2
  adb shell am instrument -w -r -e wide "$rot" -e class com.jb.streampro.StudioTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "studio/result-$rot.txt"
  for s in health sports cricket; do
    adb pull "/sdcard/Android/data/$pkg/files/$s.png" "studio/$s-$rot.png"
  done
done
grep -F "OK (2 tests)" studio/result-0.txt
grep -F "OK (2 tests)" studio/result-1.txt
adb shell am instrument -w -r -e class com.jb.streampro.ChannelBrowseLayoutTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee studio/regression.txt
grep -F 'OK (3 tests)' studio/regression.txt
