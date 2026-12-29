#!/usr/bin/env bash
# On a running emulator with app-test.apk (debug build): does the app get past a Fire OS style adbd (fakeadbd.go) with AdbLoop?
# Checked twice: with the VPN for this app and the shell user only, and for all apps.
set -u
PKG=com.moh.mawaqithome
a() { timeout 60 adb "$@"; }
CGO_ENABLED=0 go build -o fakeadbd tools/adb/fakeadbd.go || exit 1
a push fakeadbd /data/local/tmp/fakeadbd > /dev/null; a shell chmod 755 /data/local/tmp/fakeadbd
adb shell /data/local/tmp/fakeadbd > server.txt 2>&1 &
sleep 2
a shell /data/local/tmp/fakeadbd probe | grep -q '^cut off' && echo "OK: a direct call is cut off, like on Fire OS" || { echo "::error::the stand-in does not work"; cat server.txt; exit 1; }
a install -r -g app-test.apk || exit 1
bad=0
for way in 0 1; do
  a shell am force-stop $PKG; a shell pm clear $PKG > /dev/null
  a shell appops set $PKG ACTIVATE_VPN allow
  sed "s#</map>#<boolean name=\"br_loop\" value=\"true\" /><boolean name=\"br_paired\" value=\"true\" /><int name=\"br_way\" value=\"$way\" /></map>#" tools/screens/first.xml > cfg.xml
  a push cfg.xml /data/local/tmp/cfg.xml > /dev/null
  a shell "run-as $PKG mkdir -p shared_prefs; cat /data/local/tmp/cfg.xml | run-as $PKG sh -c 'cat > shared_prefs/cfg.xml'"
  a logcat -c
  a shell am start -n $PKG/.MainActivity > /dev/null
  for _ in $(seq 40); do sleep 3; a logcat -d | grep -qa 'MawaqitHome: ADB: echo connected' && break; done
  echo "== way $way"
  a logcat -d | grep -aE 'MawaqitHome: (ADB|BRIDGE)|AndroidRuntime' | cut -c1-200 | tee way.txt
  name="own way:"; [ $way = 1 ] && name="own way, all apps:"
  if grep -qF "$name got CNXN" way.txt && grep -q 'echo connected -> ok connected' way.txt; then echo "OK: the command ran"; else echo "::error::way $way: the command did not run"; bad=1; fi
  sleep 3
  a shell ip addr | grep -q '10.77.55' && { echo "::error::the VPN is still there"; bad=1; } || echo "OK: the VPN is gone"
done
sleep 5
cat server.txt
echo "== the stand-in's sockets after the app is done"
a shell "cat /proc/net/tcp /proc/net/tcp6" | grep -i ':15B3' | grep -v ' 0A ' || true
o=$(grep -c '^open' server.txt); c=$(grep -c '^closed .* cleanly' server.txt)
[ "$o" -gt 0 ] && [ "$o" = "$c" ] && echo "OK: all $o connections were closed cleanly" || { echo "::error::$o connections, only $c closed cleanly"; bad=1; }
exit $bad
