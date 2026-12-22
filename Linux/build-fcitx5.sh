#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds the Likhon Fcitx5 addon: the Rust static library and the C++ addon.
#   ./build-fcitx5.sh             builds into Linux/out-fcitx5/
# Needs: Rust (rustup, or the rust and cargo packages on Fedora), cmake, a C++20 compiler, pkg-config, and the
# Fcitx5 headers (fcitx5-devel on Fedora). Builds against Fcitx5 5.1.7 (Ubuntu 24.04) and later.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
out="$here/out-fcitx5"
target="${CARGO_TARGET_DIR:-$src/target}"
version="$(sed -n 's/^version = "\(.*\)"/\1/p' "$src/Cargo.toml" | head -1 | tr -d '\r')"
case "$version" in
'' | *[!0-9A-Za-z.+~-]*)
	echo "unsupported version: $version" >&2
	exit 1
	;;
esac

command -v cargo >/dev/null 2>&1 || {
	echo "install Rust (rustup)" >&2
	exit 1
}
command -v cmake >/dev/null 2>&1 || {
	echo "install cmake" >&2
	exit 1
}

(cd "$src" && CARGO_TARGET_DIR="$target" cargo build --release -p likhon-ffi)

cmake -S "$here/fcitx5" -B "$out" \
	-DCMAKE_BUILD_TYPE=Release \
	-DCMAKE_INSTALL_PREFIX=/usr \
	-DLIKHON_FFI_LIB="$target/release/liblikhon_ffi.a" \
	-DLIKHON_FFI_INCLUDE="$src/crates/likhon-ffi/include" \
	-DLIKHON_VERSION="$version"
cmake --build "$out" --parallel
echo "built $out/liblikhon.so ($version)"
