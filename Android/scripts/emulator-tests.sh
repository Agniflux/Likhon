#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Starts an emulator, installs the APK that testers get, and runs the tests in app/src/androidTest on it.
#   ./emulator-tests.sh <system image> <device> <app.apk> <tests.apk> <folder for screenshots and the log>
#   e.g. ./emulator-tests.sh "system-images;android-26;google_apis;x86_64" pixel_2 app.apk tests.apk out
# Needs ANDROID_HOME and hardware virtualization (/dev/kvm).
set -euo pipefail
image="${1:?}" device="${2:?}" app="${3:?}" tests="${4:?}" out="${5:?}"
sdk="${ANDROID_HOME:?}"
manager="$(dirname "$(ls -d "$sdk"/cmdline-tools/*/bin/sdkmanager | sort -V | tail -1)")"
adb="$sdk/platform-tools/adb"
mkdir -p "$out"
# The tool that makes the virtual phone and the emulator that runs it do not agree on a folder by themselves.
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.android/avd}"
mkdir -p "$ANDROID_AVD_HOME"

(yes || true) | "$manager/sdkmanager" --licenses > /dev/null
"$manager/sdkmanager" emulator platform-tools "$image" > /dev/null
echo no | "$manager/avdmanager" create avd --force --name likhon --package "$image" --device "$device"
printf 'hw.keyboard=no\nhw.ramSize=4096\nhw.gpu.enabled=yes\nhw.gpu.mode=swiftshader_indirect\ndisk.dataPartition.size=6G\n' >> "$ANDROID_AVD_HOME/likhon.avd/config.ini"

"$sdk/emulator/emulator" -avd likhon -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -memory 4096 -cores 4 -gpu swiftshader_indirect > "$out/emulator.txt" 2>&1 &
emulator=$!
trap '"$adb" emu kill > /dev/null 2>&1 || true' EXIT
"$adb" wait-for-device logcat -b main,system,crash > "$out/boot-log.txt" 2>&1 &

# Started, unlocked (apps can only read their own files after that), and the same system for 30 seconds: new Android
# images restart their system once soon after they say they have started.
# LIKHON_BUTTONS=1 uses the three navigation buttons: on Android 17 images the emulator's graphics crash the system again
# and again while the gesture bar looks at the colours under it (emulator 37.3.10, December 2026).
state() {
  if [ -n "${LIKHON_BUTTONS:-}" ]; then "$adb" shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton > /dev/null 2>&1 || true; fi
  [ "$("$adb" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] || return 0
  "$adb" shell dumpsys user 2> /dev/null | grep RUNNING_UNLOCKED > /dev/null || return 0
  "$adb" shell settings get global device_name > /dev/null 2>&1 || return 0
  "$adb" shell pidof system_server 2> /dev/null | tr -d '\r'
}
last="" steady=0
for _ in $(seq 180); do
  kill -0 "$emulator" 2> /dev/null || { echo "the emulator stopped" >&2; tail -20 "$out/emulator.txt"; exit 1; }
  now="$(state || true)"
  if [ -n "$now" ] && [ "$now" = "$last" ]; then steady=$((steady + 1)); else steady=0; fi
  [ "$now" = "$last" ] || echo "system process: ${now:-not ready}"
  last="$now"
  [ "$steady" -ge 10 ] && break
  sleep 3
done
[ "$steady" -ge 10 ] || { echo "the emulator did not settle" >&2; tail -20 "$out/emulator.txt"; grep -E "FATAL|WATCHDOG|Watchdog" "$out/boot-log.txt" | tail -20; exit 1; }
echo "Android $("$adb" shell getprop ro.build.version.release | tr -d '\r'), API $("$adb" shell getprop ro.build.version.sdk | tr -d '\r'), memory pages of $("$adb" shell getconf PAGE_SIZE | tr -d '\r') bytes"
for s in window_animation_scale transition_animation_scale animator_duration_scale; do "$adb" shell settings put global "$s" 0; done
"$adb" shell settings put secure show_ime_with_hard_keyboard 1

"$adb" install -r "$app"
"$adb" install -r "$tests"
"$adb" shell am instrument -w -r app.likhon.keyboard.test.test/androidx.test.runner.AndroidJUnitRunner | tee "$out/tests.txt" | grep -E "^INSTRUMENTATION_STATUS: (test|stack)=|^INSTRUMENTATION_CODE|^OK|^Tests run|^FAILURES|waited for" || true
"$adb" pull /sdcard/Android/data/app.likhon.keyboard.test/files/screenshots "$out/" || true
"$adb" logcat -d > "$out/logcat.txt" || true
# The keyboard never writes what is typed to the system log.
if grep -nE "আমি|বাংলা|bangladesh" "$out/logcat.txt" | grep -E "likhon|Likhon"; then echo "typed text is in the log" >&2; exit 1; fi
grep -qE "^OK \([0-9]+ tests?\)" "$out/tests.txt" || { grep -A12 "^INSTRUMENTATION_STATUS: stack=" "$out/tests.txt" || tail -40 "$out/tests.txt"; exit 1; }
