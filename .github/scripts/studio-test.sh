set -eu
mkdir -p studio
adb shell wm size 1080x2340
adb shell wm density 440
adb shell settings put system accelerometer_rotation 0
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
pkg=com.jb.streampro.player.autosort.rc6
for rot in 0 1; do
  adb shell settings put system user_rotation "$rot"
  sleep 2
  adb shell am instrument -w -r -e class com.jb.streampro.StudioTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "studio/result-$rot.txt"
  grep -F 'OK (1 test)' "studio/result-$rot.txt"
  for s in health sports cricket; do
    adb pull "/sdcard/Android/data/$pkg/files/$s.png" "studio/$s-$rot.png"
  done
done
adb shell am instrument -w -r -e class com.jb.streampro.ChannelBrowseLayoutTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee studio/regression.txt
grep -F 'OK (3 tests)' studio/regression.txt
