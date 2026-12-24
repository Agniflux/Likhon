#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds Likhon for iPhone and iPad: one unsigned .ipa for both,  Product/iOS/Likhon-<version>-iOS-unsigned.ipa
#   ./build-ios.sh engine              the Rust typing engine for devices and simulators (iOS/build/)
#   ./build-ios.sh test iphone|ipad    UI tests on that simulator; screenshots go to iOS/build/<device>/screenshots
#   ./build-ios.sh ipa                 the unsigned .ipa, checked
#   ./build-ios.sh                     engine, then ipa
# Needs: a Mac with Xcode 26 or later, Rust (rustup) and Node (one check). Nothing is signed: iOS/README.md has the signing steps.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
build="$here/build"
product="$here/../Product/iOS"
version="$(sed -n 's/^version = "\(.*\)"/\1/p' "$src/Cargo.toml" | head -1 | tr -d '\r')"
min_ios="16.0"
app_id="app.likhon.keyboard"

# Files the Xcode project expects in iOS/build: the version and the licence texts.
prepare() {
  mkdir -p "$build/Licenses" "$product"
  printf 'MARKETING_VERSION = %s\nCURRENT_PROJECT_VERSION = %s\n' "$version" "${LIKHON_BUILD_NUMBER:-1}" > "$build/Version.xcconfig"
  cp "$here/../LICENSE" "$build/Licenses/MPL-2.0.txt"
  cp "$src/assets/licenses/HindSiliguri-OFL.txt" "$src/assets/licenses/rust-crates.txt" "$build/Licenses/"
  cp "$src/assets/dict/mpl/LICENSE" "$build/Licenses/DICTIONARY-LICENSE.txt"
  cp "$src/assets/dict/mpl/SOURCE.md" "$build/Licenses/DICTIONARY-SOURCE.md"
}

engine() {
  local targets=(aarch64-apple-ios aarch64-apple-ios-sim x86_64-apple-ios)
  rustup target add "${targets[@]}"
  export IPHONEOS_DEPLOYMENT_TARGET="$min_ios"
  # Only the static library: a dynamic one cannot be used here and would have to be signed.
  local t
  for t in "${targets[@]}"; do ( cd "$src" && cargo rustc --release -p likhon-ffi --lib --crate-type staticlib --target "$t" ); done
  local out="${CARGO_TARGET_DIR:-$src/target}"
  mkdir -p "$build/simulator"
  lipo -create "$out/aarch64-apple-ios-sim/release/liblikhon_ffi.a" "$out/x86_64-apple-ios/release/liblikhon_ffi.a" \
    -output "$build/simulator/liblikhon_ffi.a"
  rm -rf "$build/LikhonEngine.xcframework"
  xcodebuild -create-xcframework -library "$out/aarch64-apple-ios/release/liblikhon_ffi.a" \
    -library "$build/simulator/liblikhon_ffi.a" -output "$build/LikhonEngine.xcframework"
}

# Apple's simulator tool sometimes hangs for good: every call has a time limit in seconds.
sim() { local s="$1"; shift; perl -e 'alarm shift; exec @ARGV' "$s" xcrun simctl "$@"; }

# A fresh simulator with the Likhon keyboard switched on, as Settings > General > Keyboard > Keyboards would do it.
simulator() {
  local name="Likhon $1" type="$2" id
  id="$(xcrun simctl list devices | sed -n "s/^ *$name (\([0-9A-F-]*\)).*/\1/p" | head -1)"
  if [ -n "$id" ]; then sim 120 shutdown "$id" >&2 || true; sim 120 delete "$id" >&2 || true; fi
  # The iOS version this Xcode was made for: a newer simulator than the Xcode does not run its tests reliably.
  local ios="${LIKHON_IOS:-$(xcrun --sdk iphonesimulator --show-sdk-version)}"
  id="$(sim 120 create "$name" "$type" "com.apple.CoreSimulator.SimRuntime.iOS-${ios//./-}")" || return 1
  defaults write com.apple.iphonesimulator ConnectHardwareKeyboard -bool false
  sim 900 bootstatus "$id" -b >&2 || return 1
  sim 300 install "$id" "$build/dd/Build/Products/Debug-iphonesimulator/Likhon.app" >&2 || return 1
  local prefs=(sim 120 spawn "$id" defaults write)
  "${prefs[@]}" .GlobalPreferences AppleKeyboards -array "en_US@sw=QWERTY;hw=Automatic" "$app_id.extension" || return 1
  "${prefs[@]}" .GlobalPreferences AppleKeyboardsExpanded -int 1 || return 1
  "${prefs[@]}" com.apple.Preferences DidShowContinuousPathIntroduction -bool true || return 1
  "${prefs[@]}" com.apple.keyboard.preferences DidShowContinuousPathIntroduction -bool true || return 1
  sim 300 shutdown "$id" >&2 || return 1
  sim 900 bootstatus "$id" -b >&2 || return 1
  # "Booted" comes long before the simulator is ready for a test on a slow runner: open the app once and let it settle.
  sim 120 launch "$id" "$app_id" >&2 || true
  sleep 45
  sim 120 terminate "$id" "$app_id" >&2 || true
  echo "$id"
}

# One pass of tests:  round <name> <simulator> <-only-testing:… or -skip-testing:…>
round() {
  local dir="$build/$kind/$1" id="$2" try; shift 2
  mkdir -p "$dir"
  # Again only when Apple's test runner could not attach to the simulator; a test that fails is never run twice.
  for try in 1 2 3; do
    rm -rf "$dir/result.xcresult"
    xcodebuild test-without-building -project "$here/Likhon.xcodeproj" -scheme Likhon -derivedDataPath "$build/dd" \
      -destination "id=$id" -parallel-testing-enabled NO -resultBundlePath "$dir/result.xcresult" "$@" 2>&1 \
      | tee "$dir/test-output.txt" | grep -E "Test (Case|Suite)|error:|PROBE|MEMORY|\*\* " || true
    grep "failed to initialize for UI testing" "$dir/test-output.txt" >/dev/null || break
    echo "the test runner could not attach (try $try)"
  done
  xcrun xcresulttool export attachments --path "$dir/result.xcresult" --output-path "$dir/raw" || true
  # Only the tests' own pictures, under their own names (not Xcode's videos and event files).
  python3 - "$dir/raw" "$build/$kind/screenshots" <<'PY'
import json, os, shutil, sys
raw, out = sys.argv[1:]
for test in json.load(open(raw + "/manifest.json")) if os.path.exists(raw + "/manifest.json") else []:
    for a in test["attachments"]:
        name = a["suggestedHumanReadableName"].split("_")[0]
        if a["exportedFileName"].endswith(".png") and " " not in name:
            shutil.copy(raw + "/" + a["exportedFileName"], f"{out}/{name}.png")
PY
  if grep -q "TEST EXECUTE SUCCEEDED" "$dir/test-output.txt"; then return 0; fi
  # Why: the simulator's crash reports, and what iOS itself said about the keyboard's process.
  mkdir -p "$dir/crashes"
  find "$HOME/Library/Logs/DiagnosticReports" -name "Likhon*" -exec cp {} "$dir/crashes/" \; 2>/dev/null || true
  ls "$dir/crashes"
  sim 120 spawn "$id" log show --last 40m --style compact --predicate \
    'eventMessage CONTAINS "app.likhon.keyboard.extension" OR (process == "LikhonKeyboard" AND messageType >= 16)' > "$dir/system-log.txt" 2>/dev/null || true
  return 1
}

run_tests() {
  local kind="$1" type
  case "$kind" in
    iphone) type="${LIKHON_IPHONE:-iPhone 16}" ;;
    ipad) type="${LIKHON_IPAD:-iPad Pro 11-inch (M4)}" ;;
    *) echo "test iphone or test ipad" >&2; exit 2 ;;
  esac
  prepare
  [ -d "$build/LikhonEngine.xcframework" ] || engine
  rm -rf "${build:?}/$kind"
  mkdir -p "$build/$kind/screenshots"
  xcodebuild build-for-testing -quiet -project "$here/Likhon.xcodeproj" -scheme Likhon -derivedDataPath "$build/dd" \
    -destination "generic/platform=iOS Simulator" ARCHS="$(uname -m)" CODE_SIGNING_ALLOWED=YES CODE_SIGN_IDENTITY=-
  local id="" try status=0 t="-only-testing:LikhonUITests"
  for try in 1 2 3; do
    id="$(simulator "$kind" "$type")" && break
    id=""; echo "the simulator did not start (try $try)"
  done
  [ -n "$id" ] || return 1
  if [ -n "${LIKHON_ONLY:-}" ]; then
    local only=() one; for one in $LIKHON_ONLY; do only+=("$t/$one"); done
    round only "$id" "${only[@]}" ${LIKHON_REPEAT:+-test-iterations "$LIKHON_REPEAT"} || status=1
  else
    # A new simulator is so slow at first that Apple's test tool gives up on it. This pass only warms it up; its result
    # does not count, and the same test runs again below.
    round warm-up "$id" "$t/KeyboardTests/test2FieldAndWebPage" || echo "(warm-up: not counted)"
    round light "$id" "-skip-testing:LikhonUITests/KeyboardTests/testFloatingKeyboard" || status=1
    sim 120 ui "$id" appearance dark || status=1
    sleep 5
    round dark "$id" "$t/KeyboardTests/test8Screenshots" "$t/SetupTests/testLooks" || status=1
    sim 120 ui "$id" appearance light || true
    # Last, because a floating keyboard stays afloat.
    if [ "$kind" = ipad ]; then round floating "$id" "$t/KeyboardTests/testFloatingKeyboard" || status=1; fi
  fi
  sim 120 shutdown "$id" || true
  return $status
}

ipa() {
  prepare
  [ -d "$build/LikhonEngine.xcframework" ] || engine
  rm -rf "$build/release" "$build/ipa"
  xcodebuild build -quiet -project "$here/Likhon.xcodeproj" -scheme Likhon -configuration Release -derivedDataPath "$build/release" \
    -destination "generic/platform=iOS" CODE_SIGNING_ALLOWED=NO
  mkdir -p "$build/ipa/Payload"
  cp -R "$build/release/Build/Products/Release-iphoneos/Likhon.app" "$build/ipa/Payload/"
  local ipa="$product/Likhon-$version-iOS-unsigned.ipa"
  rm -f "$ipa"
  ( cd "$build/ipa" && zip -qry -9 "$ipa" Payload )
  check_ipa "$ipa"
  ( cd "$product" && shasum -a 256 "$(basename "$ipa")" > SHA256SUMS.txt )
  echo "built $ipa ($(stat -f %z "$ipa") bytes, build ${LIKHON_BUILD_NUMBER:-1})"
}

# Looks inside the finished .ipa, not at what the build meant to put there.
check_ipa() {
  local dir="$build/ipa/check" bad=0 f
  rm -rf "$dir"; mkdir -p "$dir"; unzip -q "$1" -d "$dir"
  local app="$dir/Payload/Likhon.app"
  local ext="$app/PlugIns/LikhonKeyboard.appex"
  fail() { echo "ipa: $1" >&2; bad=1; }
  plist() { /usr/libexec/PlistBuddy -c "Print :$2" "$1/Info.plist" 2>/dev/null || true; }
  for f in Likhon eula.en.txt eula.bn.txt NOTICE NOTICES.md SOURCE-OFFER.txt text.json Assets.car \
           Licenses/MPL-2.0.txt Licenses/HindSiliguri-OFL.txt Licenses/rust-crates.txt Licenses/DICTIONARY-LICENSE.txt Licenses/DICTIONARY-SOURCE.md; do
    [ -s "$app/$f" ] || fail "the app lacks $f"
  done
  for f in LikhonKeyboard words.full.sqlite probhat.json jatiya.json HindSiliguri-Regular.ttf HindSiliguri-SemiBold.ttf text.json; do
    [ -s "$ext/$f" ] || fail "the keyboard lacks $f"
  done
  cmp -s "$ext/words.full.sqlite" "$src/assets/dict/mpl/words.full.sqlite" || fail "the dictionary is not the one in Source"
  [ ! -e "$app/words.full.sqlite" ] || fail "the dictionary is in the app too"
  for f in "$app" "$ext"; do
    [ "$(plist "$f" CFBundleShortVersionString)" = "$version" ] || fail "wrong version in $f"
    [ "$(plist "$f" MinimumOSVersion)" = "$min_ios" ] || fail "wrong minimum iOS in $f"
    [ ! -e "$f/_CodeSignature" ] && [ ! -e "$f/embedded.mobileprovision" ] || fail "$f is signed"
  done
  [ "$(plist "$app" UIDeviceFamily | grep -cE '^ +[12]$')" = 2 ] || fail "not for both iPhone and iPad"
  [ "$(plist "$ext" NSExtension:NSExtensionAttributes:RequestsOpenAccess)" = false ] || fail "the keyboard asks for full access"
  if /usr/libexec/PlistBuddy -x -c Print "$app/Info.plist" | grep UsageDescription >/dev/null; then fail "the app asks for a permission"; fi
  for f in "$app/Likhon" "$ext/LikhonKeyboard"; do
    [ "$(lipo -archs "$f")" = arm64 ] || fail "$f is not arm64"
    if strings - "$f" | grep likhonTestFields >/dev/null; then fail "$f holds the test page"; fi
    # The keyboard must not even be able to reach a network.
    if [ "$f" = "$ext/LikhonKeyboard" ] && nm -u "$f" | grep -E '_(OBJC_CLASS_\$_NSURLSession|socket|connect|getaddrinfo|nw_)'; then fail "the keyboard links network calls"; fi
  done
  node "$src/scripts/check-unijoy-excluded.mjs" "$dir" || fail "UniJoy"
  [ $bad = 0 ] && echo "ipa: checked" || exit 1
}

case "${1:-all}" in
  engine) prepare; engine ;;
  test) run_tests "${2:-iphone}" ;;
  ipa) ipa ;;
  all) prepare; engine; ipa ;;
  *) sed -n '4,9p' "$0" | cut -c3-; exit 2 ;;
esac
