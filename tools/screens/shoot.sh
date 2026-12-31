#!/usr/bin/env bash
# Opens the test app on a running emulator at several screen sizes and takes a picture of each.
#   shoot.sh <phone-up|phone-wide|screen|tablet7|tablet|tv|tv-4k> <out folder>
# <name>.png = first install (new look). OLD=1 adds old-<name>.png = an installation from before the new look.
set -u
KIND=$1; OUT=$2; mkdir -p "$OUT"
PKG=com.moh.mawaqithome
HERE=$(cd "$(dirname "$0")" && pwd)
a() { timeout 60 adb "$@"; }
# just after the boot the emulator can go "offline" for a moment: wait until it answers, and try again
installed=0
for _ in 1 2 3 4 5; do
  a wait-for-device
  a install -r -g app-test.apk > /dev/null && { installed=1; break; }
  sleep 5
done
[ $installed = 1 ] || { echo "NOT-INSTALLED"; exit 1; }
a shell settings put secure immersive_mode_confirmations confirmed
a shell settings put global window_animation_scale 0
a shell settings put system accelerometer_rotation 0
a shell settings put system screen_off_timeout 1800000
case $KIND in
  tv) SIZES="tv-1080p:-:- tv-720p:1280x720:213" ;;
  tv-4k) SIZES="tv-4k:-:-" ;;
  phone-up) SIZES="phone-small-up:720x1280:320 phone-up:1080x2340:450 fold-open:1812x2176:420" ;;
  phone-wide) SIZES="phone-wide:2340x1080:450 phone-small-wide:1280x720:320" ;;
  screen) SIZES="screen-wide:1920x1080:160 screen-up:1080x1920:160" ;;
  tablet7) SIZES="tablet7-up:800x1280:213 tablet7-wide:1280x800:213" ;;
  tablet) SIZES="tablet-up:1600x2560:320 tablet-wide:2560x1600:320" ;;
esac
alive() { timeout 30 adb shell true || { echo "EMULATOR-HUNG at $1"; exit 1; }; }     # it sometimes freezes on a new size
picture() {      # name, settings file
  alive "$1"
  a shell am force-stop $PKG
  a shell pm clear $PKG > /dev/null
  for p in ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION POST_NOTIFICATIONS; do a shell pm grant $PKG android.permission.$p 2>/dev/null; done
  a push "$2" /data/local/tmp/cfg.xml > /dev/null 2>&1
  a shell "run-as $PKG mkdir -p shared_prefs; cat /data/local/tmp/cfg.xml | run-as $PKG sh -c 'cat > shared_prefs/cfg.xml'"
  a logcat -c
  a shell am start -W -n $PKG/.MainActivity > /dev/null
  sleep 8
  if ! a logcat -d | grep -qa "MawaqitHome: LAYOUT"; then      # not on screen: say why, then start it again
    echo "NOT-STARTED $1"
    a logcat -d | grep -aE "mawaqithome|MawaqitHome|AndroidRuntime" | tail -40 | cut -c1-260
    a shell am start -W -n $PKG/.MainActivity
  fi
  for _ in $(seq 25); do sleep 3; alive "$1"; a logcat -d | grep -qa "MawaqitHome: PRAYER: .*:.* | next" && break; done     # the mosque page is there
  sleep 12
  a exec-out screencap -p > "$OUT/$1.png"
  a forward tcp:9222 "localabstract:webview_devtools_remote_$(a shell pidof $PKG | tr -d '\r')" > /dev/null
  timeout 20 node "$HERE/rects.js" > "$OUT/$1.json" || true
  a logcat -d | grep -aE "MawaqitHome: (LAYOUT|WEATHER|PAGE|PRAYER|MATCH)|AndroidRuntime: |MawaqitHome.*(xception|rror)" | tail -8 | cut -c1-220
}
# the same screen turned, with the countdown card, and with the page's adhan / iqama views
states() {
  sed 's#</map>#    <boolean name="cd_show" value="true" />\n</map>#' "$HERE/first.xml" > cd.xml
  sed '/url_v2/d' "$HERE/first.xml" > none.xml
  picture "$1-no-mosque" none.xml
  picture "$1-countdown" cd.xml
  for v in adhan iqama; do
    timeout 20 node "$HERE/rects.js" $v
    sleep 2
    a exec-out screencap -p > "$OUT/$1-$v.png"
  done
}
# Ramadan mode switched on by hand, and a khatma reading over the last surahs up to the end of the Quran
ramadan() {
  sed 's#</map>#    <string name="ram_mode">on</string>\n</map>#' "$HERE/first.xml" > ram.xml
  picture "$1-ramadan" ram.xml
  a logcat -d | grep -aE "MawaqitHome: (RAMADAN|MATCH)" | cut -c1-200
}
khatma() {
  sed 's#</map>#    <boolean name="kh_on" value="true" />\n    <int name="kh_pos" value="6224" />\n</map>#' "$HERE/first.xml" > kh.xml
  picture "$1-khatma-before" kh.xml
  now=$(a shell date +%s000 | tr -d '\r')
  a shell am start -n $PKG/.MainActivity --el quran 9000100 --el quran_at "$now" --el quran_due "$now" > /dev/null
  for _ in $(seq 40); do sleep 3; a logcat -d | grep -qa "KHATMA: goes on with surah 113" && break; done
  sleep 12
  a exec-out screencap -p > "$OUT/$1-khatma.png"
  for _ in $(seq 40); do sleep 2; a logcat -d | grep -qa "KHATMA: finished" && break; done
  sleep 2
  a exec-out screencap -p > "$OUT/$1-khatma-end.png"
  sleep 10
  a logcat -d | grep -aE "MawaqitHome: (KHATMA|QURAN|RETURN|RAMADAN)|AndroidRuntime: " | tail -40 | cut -c1-200
  a shell "run-as $PKG cat shared_prefs/cfg.xml" | grep -a 'name="kh_'
}
turned() {       # name, size: turns the running app without a restart
  a shell wm size "$2"; sleep 12
  a exec-out screencap -p > "$OUT/$1.png"
}
sed 's#</map>#    <int name="last_code" value="1" />\n</map>#' "$HERE/first.xml" > old.xml
for s in $SIZES; do
  IFS=: read -r name size dpi <<< "$s"
  if [ "$size" != - ]; then a shell am force-stop $PKG; a shell wm density "$dpi"; sleep 3; a shell wm size "$size"; sleep 8; alive "resize to $name"; fi
  picture "$name" "$HERE/first.xml"
  [ "${OLD:-0}" = 1 ] && picture "old-$name" old.xml
  case $name in
    tv-1080p) sed '/url_v2/d' "$HERE/first.xml" > none.xml; picture tv-1080p-no-mosque none.xml; ramadan tv-1080p; khatma tv-1080p ;;      # asks for the mosque
    phone-up) states phone-up; ramadan phone-up; khatma phone-up; picture phone-up-again "$HERE/first.xml"; turned phone-up-turned 2340x1080 ;;
    tablet-wide) states tablet-wide; picture tablet-wide-again "$HERE/first.xml"; turned tablet-wide-turned 1600x2560 ;;
  esac
done
exit 0
