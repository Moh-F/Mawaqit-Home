#!/usr/bin/env bash
# Opens the debug app on a running emulator at many screen sizes and takes a picture of each.
#   shoot.sh <phone-up|phone-wide|tablet|tv> <out folder>
# Every size starts like a first install (app data cleared); only the place for the weather is fixed.
set -u
KIND=$1; OUT=$2; mkdir -p "$OUT"
PKG=com.moh.mawaqithome
HERE=$(cd "$(dirname "$0")" && pwd)
APK=app-test.apk
adb install -r -g "$APK" > /dev/null || exit 1
adb shell settings put global window_animation_scale 0
adb shell settings put system accelerometer_rotation 0
adb shell settings put system screen_off_timeout 1800000
case $KIND in
  tv) SIZES="tv-720p:1280x720:213 tv-1080p:1920x1080:320 tv-4k:3840x2160:640" ;;
  phone-up) SIZES="phone-small-up:720x1280:320 phone-up:1080x2340:450 fold-open:1812x2176:420" ;;
  phone-wide) SIZES="phone-wide:2340x1080:450 phone-small-wide:1280x720:320 screen-wide:1920x1080:160 screen-up:1080x1920:160" ;;
  tablet) SIZES="tablet7-up:800x1280:213 tablet7-wide:1280x800:213 tablet-up:1600x2560:320 tablet-wide:2560x1600:320" ;;
esac
for s in $SIZES; do
  IFS=: read -r name size dpi <<< "$s"
  adb shell am force-stop $PKG
  adb shell wm size "$size"; adb shell wm density "$dpi"
  sleep 4
  adb shell pm clear $PKG > /dev/null
  for p in ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p 2>/dev/null; done
  adb push -p "$HERE/first.xml" /data/local/tmp/cfg.xml > /dev/null 2>&1
  adb shell "run-as $PKG mkdir -p shared_prefs; cat /data/local/tmp/cfg.xml | run-as $PKG sh -c 'cat > shared_prefs/cfg.xml'"
  adb shell am start -W -n $PKG/.MainActivity > /dev/null
  sleep 38
  adb exec-out screencap -p > "$OUT/$name.png"
  adb forward tcp:9222 "localabstract:webview_devtools_remote_$(adb shell pidof $PKG | tr -d '\r')" > /dev/null
  timeout 20 node "$HERE/rects.js" > "$OUT/$name.json" 2> "$OUT/$name.err" || head -3 "$OUT/$name.err"
  adb logcat -d | grep -aE "LAYOUT|WEATHER.*card|AndroidRuntime: |LOOK" | tail -8 | cut -c1-220
  adb logcat -c
done
adb shell wm size reset; adb shell wm density reset
