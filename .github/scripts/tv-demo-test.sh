set -eu
mkdir -p demo
adb shell wm size 1440x3120
adb shell wm density 600
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
pkg=com.jb.streampro.player.autosort.rc6
adb shell am instrument -w -r -e class com.jb.streampro.TvDemoModeTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee demo/result.txt
adb pull "/sdcard/Android/data/$pkg/files/." demo/ || true
grep -F "OK (2 tests)" demo/result.txt
