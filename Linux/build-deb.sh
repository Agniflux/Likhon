#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds likhon-common_<version>_all.deb and ibus-likhon_<version>_<arch>.deb from the engine built by ./build.sh.
#   ./build-deb.sh            output: Product/Linux/
# Needs: dpkg-deb (dpkg-dev), strip. Run ./build.sh first. Both packages install only system files under /usr
# (the engine, its IBus component file, the shared dictionary, agreement and licence files); they write nothing to
# a person's home folder.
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
arch="$(dpkg --print-architecture)"
common_pkg="likhon-common"
ibus_pkg="ibus-likhon"
common="$(mktemp -d)"
ibus="$(mktemp -d)"
trap 'rm -rf "$common" "$ibus"' EXIT

[ -x "$out/ibus-engine-likhon" ] || {
	echo "run ./build.sh first" >&2
	exit 1
}

"$here/stage-common.sh" "$common"
"$here/stage-tree.sh" "$ibus"
strip --strip-unneeded "$ibus/usr/lib/ibus-likhon/ibus-engine-likhon"
# Only the Debian packaging is left to add: the documentation folders and the control areas.
install -d "$common/usr/share/doc/$common_pkg" "$common/DEBIAN" "$ibus/usr/share/doc/$ibus_pkg" "$ibus/DEBIAN"

cat >"$common/usr/share/doc/$common_pkg/copyright" <<EOF
Format: https://www.debian.org/doc/packaging-manuals/copyright-format/1.0/
Upstream-Name: Likhon
Source: https://likhon.agniflux.com

Files: *
Copyright: Agniflux Enterprise
License: MPL-2.0
 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
 not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.

Files: usr/share/likhon/words.sqlite
Copyright: Avro Keyboard contributors; Agniflux Enterprise
License: MPL-2.0
 The dictionary is derived from Avro Keyboard's word list (MPL-2.0) and
 Likhon's own additions. See usr/share/likhon/LICENSE and
 usr/share/likhon/SOURCE.md.
EOF
chmod 0644 "$common/usr/share/doc/$common_pkg/copyright"

cat >"$ibus/usr/share/doc/$ibus_pkg/copyright" <<EOF
Format: https://www.debian.org/doc/packaging-manuals/copyright-format/1.0/
Upstream-Name: Likhon
Source: https://likhon.agniflux.com

Files: *
Copyright: Agniflux Enterprise
License: MPL-2.0
 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
 not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
EOF
chmod 0644 "$ibus/usr/share/doc/$ibus_pkg/copyright"

common_size_kb="$(du -sk "$common/usr" | cut -f1)"
# Up to 0.2.1, ibus-likhon carried /usr/bin/likhon-delete-words itself. Replaces lets this package take the file over
# when someone upgrades from that single package, instead of dpkg stopping with "trying to overwrite".
cat >"$common/DEBIAN/control" <<EOF
Package: $common_pkg
Version: $version
Section: utils
Priority: optional
Architecture: all
Recommends: fonts-noto-core, zenity | kdialog
Replaces: ibus-likhon (<= $version)
Installed-Size: $common_size_kb
Maintainer: Agniflux Enterprise <info@agniflux.com>
Homepage: https://likhon.agniflux.com
Description: Shared data for Likhon input methods
 The dictionary, the first-run agreement with its texts and helper, the
 command that deletes learned words, and the licence notices used by the
 Likhon input methods.
EOF

ibus_size_kb="$(du -sk "$ibus/usr" | cut -f1)"
cat >"$ibus/DEBIAN/control" <<EOF
Package: $ibus_pkg
Version: $version
Section: utils
Priority: optional
Architecture: $arch
Depends: likhon-common (= $version), ibus (>= 1.5), libc6 (>= 2.31), libglib2.0-0
Installed-Size: $ibus_size_kb
Maintainer: Agniflux Enterprise <info@agniflux.com>
Homepage: https://likhon.agniflux.com
Description: Likhon, free Bangla phonetic typing for IBus
 Type Bangla with English letters (ami -> আমি). Shows the word being typed with suggestions from a built-in
 dictionary, and commits it when it ends.
 Nothing you type is sent anywhere. Learned words stay on your computer.
 .
 After installing, add "Likhon (Bangla phonetic)" under Settings > Keyboard > Input Sources (GNOME), or run
 ibus-setup on other desktops. If it does not appear, run: ibus restart
EOF

cat >"$ibus/DEBIAN/postinst" <<'EOF'
#!/bin/sh
set -e
# Nothing to register system-wide: ibus-daemon reads /usr/share/ibus/component/ when a session starts or restarts.
exit 0
EOF
chmod 0755 "$ibus/DEBIAN/postinst"

mkdir -p "$here/../Product/Linux"
common_deb="$here/../Product/Linux/${common_pkg}_${version}_all.deb"
ibus_deb="$here/../Product/Linux/${ibus_pkg}_${version}_${arch}.deb"
dpkg-deb --build --root-owner-group "$common" "$common_deb" >/dev/null
dpkg-deb --build --root-owner-group "$ibus" "$ibus_deb" >/dev/null
for deb in "$common_deb" "$ibus_deb"; do
	echo "built $deb ($(stat -c %s "$deb") bytes)"
done
"$here/write-sums.sh" "$version"
for deb in "$common_deb" "$ibus_deb"; do
	dpkg-deb --info "$deb" | sed -n '1,14p'
done
