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

"$sdk/emulator/emulator" -avd likhon -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect > "$out/emulator.txt" 2>&1 &
emulator=$!
trap '"$adb" emu kill > /dev/null 2>&1 || true' EXIT
for _ in $(seq 300); do
  kill -0 "$emulator" 2> /dev/null || { echo "the emulator stopped" >&2; tail -20 "$out/emulator.txt"; exit 1; }
  [ "$("$adb" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && break
  sleep 2
done
[ "$("$adb" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] || { echo "the emulator did not start" >&2; tail -50 "$out/emulator.txt"; exit 1; }
# The phone has started, but apps can only read their own files once it is unlocked.
for _ in $(seq 60); do
  if "$adb" shell dumpsys user 2> /dev/null | grep RUNNING_UNLOCKED > /dev/null; then break; fi
  sleep 2
done
sleep 10
echo "Android $("$adb" shell getprop ro.build.version.release | tr -d '\r'), API $("$adb" shell getprop ro.build.version.sdk | tr -d '\r'), memory pages of $("$adb" shell getconf PAGE_SIZE | tr -d '\r') bytes"
for s in window_animation_scale transition_animation_scale animator_duration_scale; do "$adb" shell settings put global "$s" 0; done
"$adb" shell settings put secure show_ime_with_hard_keyboard 1

"$adb" install -r "$app"
"$adb" install -r "$tests"
"$adb" logcat -c || true
"$adb" shell am instrument -w -r app.likhon.keyboard.test.test/androidx.test.runner.AndroidJUnitRunner | tee "$out/tests.txt" | grep -E "^INSTRUMENTATION_STATUS: (test|stack)=|^INSTRUMENTATION_CODE|^OK|^Tests run|^FAILURES|waited for" || true
"$adb" pull /sdcard/Android/data/app.likhon.keyboard.test/files/screenshots "$out/" || true
"$adb" logcat -d > "$out/logcat.txt" || true
# The keyboard never writes what is typed to the system log.
if grep -nE "আমি|বাংলা|bangladesh" "$out/logcat.txt" | grep -E "likhon|Likhon"; then echo "typed text is in the log" >&2; exit 1; fi
grep -qE "^OK \([0-9]+ tests?\)" "$out/tests.txt" || { grep -A12 "^INSTRUMENTATION_STATUS: stack=" "$out/tests.txt" || tail -40 "$out/tests.txt"; exit 1; }
