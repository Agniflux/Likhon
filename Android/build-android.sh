#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds the Likhon Android test app:  Product/Android/Likhon-<version>-android-test.apk
#   ./build-android.sh            the engine for every processor type, then the APK
#   ./build-android.sh --engine   only the engine (then use Gradle or Android Studio)
#   ./build-android.sh --test     the engine for this computer, then the tests that need no phone
# Needs: Rust (rustup), Node, Java 17 or later, and the Android SDK with the NDK (ANDROID_HOME; README.md says which).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
product="$here/../Product/Android"
target="${CARGO_TARGET_DIR:-$src/target}"
version="$(sed -n 's/^version = "\(.*\)"/\1/p' "$src/Cargo.toml" | head -1 | tr -d '\r')"
ndk_version="$(sed -n 's/^ *ndkVersion = "\(.*\)"/\1/p' "$here/app/build.gradle.kts")"
min_sdk="$(sed -n 's/^ *minSdk = \([0-9]*\)/\1/p' "$here/app/build.gradle.kts")"
: "${ANDROID_HOME:?set ANDROID_HOME to the Android SDK folder}"

# The person's words are saved after each word typed. In SQLite's write-ahead mode that is safe without waiting for the
# disk every time (only the last words could be lost in a power cut), and typing must not wait.
export LIBSQLITE3_FLAGS="-DSQLITE_DEFAULT_WAL_SYNCHRONOUS=1"

if [ "${1:-}" = "--test" ]; then
  ( cd "$src" && cargo build --release --locked -p likhon-jni )
  LIKHON_HOST_LIB="$target/release" exec "$here/gradlew" -p "$here" :app:testTrialUnitTest
fi

# 1. The engine, once per processor type.
ndk="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/$ndk_version}"
bin="$(echo "$ndk"/toolchains/llvm/prebuilt/*/bin)"
[ -d "$bin" ] || { echo "no NDK $ndk_version in $ANDROID_HOME (sdkmanager \"ndk;$ndk_version\")" >&2; exit 1; }
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
jni="$here/app/src/main/jniLibs"
rm -rf "$jni"
# 16 KB memory pages: newer phones need every loadable segment aligned to them.
flags="-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-z,common-page-size=16384"
targets=()
prepare() { # Rust target, compiler prefix
  local env="${1//-/_}"
  export "CC_$env=$bin/$2$min_sdk-clang" "AR_$env=$bin/llvm-ar"
  export "CARGO_TARGET_${env^^}_LINKER=$bin/$2$min_sdk-clang" "CARGO_TARGET_${env^^}_RUSTFLAGS=$flags"
  targets+=(--target "$1")
}
prepare aarch64-linux-android aarch64-linux-android
prepare armv7-linux-androideabi armv7a-linux-androideabi
prepare x86_64-linux-android x86_64-linux-android
( cd "$src" && cargo build --release --locked -p likhon-jni "${targets[@]}" )
for pair in aarch64-linux-android:arm64-v8a armv7-linux-androideabi:armeabi-v7a x86_64-linux-android:x86_64; do
  install -D "$target/${pair%%:*}/release/liblikhon_jni.so" "$jni/${pair##*:}/liblikhon_jni.so"
done
if [ "${1:-}" = "--engine" ]; then exit 0; fi

# 2. The app.
"$here/gradlew" -p "$here" :app:assembleTrial
mkdir -p "$product"
apk="$product/Likhon-$version-android-test.apk"
cp "$here/app/build/outputs/apk/trial/app-trial.apk" "$apk"
bash "$here/scripts/check-apk.sh" "$apk"
( cd "$product" && sha256sum "$(basename "$apk")" > SHA256SUMS.txt )
echo "built $apk"
