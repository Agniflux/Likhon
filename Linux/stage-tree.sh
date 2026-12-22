#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Stages the IBus files: the engine built by ./build.sh and its IBus component file. The dictionary, the agreement
# texts and helper, the licence notices and the learned-word deletion command come from stage-common.sh.
#   ./stage-tree.sh ROOT      fills ROOT/usr, for build-deb.sh and the RPM build. Run ./build.sh first.
# The engine is left unstripped (the caller strips it); ROOT/DEBIAN and the other packaging files stay with the caller.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
out="$here/out"
version="$(sed -n 's/^version = "\(.*\)"/\1/p' "$src/Cargo.toml" | head -1 | tr -d '\r')"
case "$version" in
'' | *[!0-9A-Za-z.+~-]*)
	echo "unsupported version: $version" >&2
	exit 1
	;;
esac
root="${1:?usage: stage-tree.sh ROOT}"

[ -x "$out/ibus-engine-likhon" ] || {
	echo "run ./build.sh first" >&2
	exit 1
}

install -d "$root/usr/lib/ibus-likhon" "$root/usr/share/ibus/component"
install -m 0755 "$out/ibus-engine-likhon" "$root/usr/lib/ibus-likhon/ibus-engine-likhon"
sed -e "s|@LIBEXEC@|/usr/lib/ibus-likhon|" -e "s|@VERSION@|$version|" "$here/ibus-engine/likhon.xml.in" >"$root/usr/share/ibus/component/likhon.xml"
chmod 0644 "$root/usr/share/ibus/component/likhon.xml"
