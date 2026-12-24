#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Tests the keyboard's typing logic (LikhonKeyboard/Core) against the real engine and dictionary, without a
# simulator: on a Mac or on Linux with Swift 6 and Rust.  ./run-core-tests.sh
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
out="$here/build/core-tests"
lib="${CARGO_TARGET_DIR:-$src/target}/release"
mkdir -p "$out"
( cd "$src" && cargo build --release -p likhon-ffi )
swiftc -swift-version 5 -I "$src/crates/likhon-ffi/include" -import-objc-header "$here/Config/Bridging-Header.h" \
  "$here"/LikhonKeyboard/Core/*.swift "$here"/CoreTests/*.swift -L "$lib" -llikhon_ffi -Xlinker -rpath -Xlinker "$lib" -o "$out/core-tests"
"$out/core-tests" "$src"
