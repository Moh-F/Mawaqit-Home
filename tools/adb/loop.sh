#!/usr/bin/env bash
# On a running emulator with app-test.apk (debug build): does the app reach its own device's adbd through AdbLoop?
# Checked twice: with the VPN for this app only, and for all apps.
set -u
PKG=com.moh.mawaqithome
a() { timeout 60 adb "$@"; }
listening() { a shell 'cat /proc/net/tcp /proc/net/tcp6' | grep -qi ':15B3 .* 0A '; }      # 15B3 = 5555, 0A = LISTEN
if ! listening; then
  a root; sleep 3; a wait-for-device
  a shell 'setprop service.adb.tcp.port 5555; stop adbd; start adbd' || true
  sleep 5; a wait-for-device
fi
listening && echo "adbd listens on 5555" || echo "::warning::adbd does not listen on 5555"
a install -r -g app-test.apk > /dev/null || a install -r app-test.apk || exit 1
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
  if grep -qF "$name got" way.txt; then echo "OK: adbd answered"; else echo "::error::way $way: adbd did not answer"; bad=1; fi
  sleep 3
  a shell ip addr | grep -q '10.77.55' && { echo "::error::the VPN is still there"; bad=1; } || echo "OK: the VPN is gone"
done
exit $bad
