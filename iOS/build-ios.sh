#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds Likhon for iPhone and iPad: one unsigned .ipa for both,  Product/iOS/Likhon-<version>-iOS-unsigned.ipa
#   ./build-ios.sh engine              the Rust typing engine for devices and simulators (iOS/build/)
#   ./build-ios.sh test iphone|ipad    UI tests on that simulator; screenshots go to iOS/build/<device>/screenshots
#   ./build-ios.sh ipa                 the unsigned .ipa, checked
#   ./build-ios.sh                     engine, then ipa
# Needs: a Mac with Xcode 16 or later, and Rust (rustup). Nothing is signed: iOS/README.md has the signing steps.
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
  local args=()
  for t in "${targets[@]}"; do args+=(--target "$t"); done
  # Only the static library: a dynamic one cannot be used here and would have to be signed.
  ( cd "$src" && cargo rustc --release -p likhon-ffi --lib --crate-type staticlib "${args[@]}" )
  local out="${CARGO_TARGET_DIR:-$src/target}"
  mkdir -p "$build/simulator"
  lipo -create "$out/aarch64-apple-ios-sim/release/liblikhon_ffi.a" "$out/x86_64-apple-ios/release/liblikhon_ffi.a" \
    -output "$build/simulator/liblikhon_ffi.a"
  rm -rf "$build/LikhonEngine.xcframework"
  xcodebuild -create-xcframework -library "$out/aarch64-apple-ios/release/liblikhon_ffi.a" \
    -library "$build/simulator/liblikhon_ffi.a" -output "$build/LikhonEngine.xcframework"
}

# A fresh simulator with the Likhon keyboard switched on, as Settings > General > Keyboard > Keyboards would do it.
simulator() {
  local name="Likhon $1" type="$2" id
  id="$(xcrun simctl list devices | sed -n "s/^ *$name (\([0-9A-F-]*\)).*/\1/p" | head -1)"
  [ -n "$id" ] && xcrun simctl delete "$id"
  # The iOS version this Xcode was made for: a newer simulator than the Xcode does not run its tests reliably.
  local ios="${LIKHON_IOS:-$(xcrun --sdk iphonesimulator --show-sdk-version)}"
  id="$(xcrun simctl create "$name" "$type" "com.apple.CoreSimulator.SimRuntime.iOS-${ios//./-}")"
  defaults write com.apple.iphonesimulator ConnectHardwareKeyboard -bool false
  xcrun simctl bootstatus "$id" -b >&2
  xcrun simctl install "$id" "$build/dd/Build/Products/Debug-iphonesimulator/Likhon.app"
  local prefs=(xcrun simctl spawn "$id" defaults write)
  "${prefs[@]}" .GlobalPreferences AppleKeyboards -array "en_US@sw=QWERTY;hw=Automatic" "$app_id.extension"
  "${prefs[@]}" .GlobalPreferences AppleKeyboardsExpanded -int 1
  "${prefs[@]}" com.apple.Preferences DidShowContinuousPathIntroduction -bool true
  "${prefs[@]}" com.apple.keyboard.preferences DidShowContinuousPathIntroduction -bool true
  xcrun simctl shutdown "$id"
  xcrun simctl bootstatus "$id" -b >&2
  echo "$id"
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
  mkdir -p "$build/$kind"
  xcodebuild build-for-testing -quiet -project "$here/Likhon.xcodeproj" -scheme Likhon -derivedDataPath "$build/dd" \
    -destination "generic/platform=iOS Simulator" ARCHS="$(uname -m)" CODE_SIGNING_ALLOWED=YES CODE_SIGN_IDENTITY=-
  local id; id="$(simulator "$kind" "$type")"
  rm -rf "$build/$kind/result.xcresult" "$build/$kind/screenshots"
  local status=0
  xcodebuild test-without-building -project "$here/Likhon.xcodeproj" -scheme Likhon -derivedDataPath "$build/dd" \
    -destination "id=$id" -parallel-testing-enabled NO -resultBundlePath "$build/$kind/result.xcresult" \
    ${LIKHON_ONLY:+-only-testing:"LikhonUITests/$LIKHON_ONLY"} 2>&1 | tee "$build/$kind/test-output.txt" \
    | grep -E "Test (Case|Suite)|error:|PROBE|MEMORY|\*\* " || status=$?
  grep -q "TEST EXECUTE SUCCEEDED" "$build/$kind/test-output.txt" && status=0 || status=1
  xcrun xcresulttool export attachments --path "$build/$kind/result.xcresult" --output-path "$build/$kind/screenshots" || true
  xcrun simctl shutdown "$id" || true
  return $status
}

case "${1:-all}" in
  engine) prepare; engine ;;
  test) run_tests "${2:-iphone}" ;;
  *) echo "not built yet" >&2; exit 2 ;;
esac
