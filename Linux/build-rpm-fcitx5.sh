#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds the fcitx5-likhon RPM (Release 1%{?dist}) from the addon built by ./build-fcitx5.sh.
#   ./build-rpm-fcitx5.sh         output: Product/Linux/
# Needs: rpm-build and redhat-rpm-config (rpmbuild). Run ./build-fcitx5.sh first. The package installs only system
# files under /usr (the addon and its Fcitx5 configuration); it writes nothing to a person's home folder.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
out="$here/out-fcitx5"
addon="$here/fcitx5"
product="$here/../Product/Linux"
version="$(sed -n 's/^version = "\(.*\)"/\1/p' "$src/Cargo.toml" | head -1 | tr -d '\r')"
# RPM Version cannot contain a hyphen: 0.2.1-alpha.1 becomes 0.2.1~alpha.1, which RPM sorts before 0.2.1.
rpm_version="${version//-/\~}"
case "$rpm_version" in
'' | *[!0-9A-Za-z.+~]*)
	echo "unsupported version: $version" >&2
	exit 1
	;;
esac
top="$(mktemp -d)"
trap 'rm -rf "$top"' EXIT

[ -d "$addon" ] || {
	echo "missing addon sources: $addon" >&2
	exit 1
}
[ -f "$out/liblikhon.so" ] || {
	echo "run ./build-fcitx5.sh first" >&2
	exit 1
}
command -v rpmbuild >/dev/null 2>&1 || {
	echo "install rpm-build" >&2
	exit 1
}

mkdir -p "$top"/{BUILD,BUILDROOT,RPMS,SOURCES,SPECS,SRPMS}
tree="$top/SOURCES/tree"
libdir="$(rpm --eval '%{_libdir}')"
install -d "$tree$libdir/fcitx5" "$tree/usr/share/fcitx5/addon" "$tree/usr/share/fcitx5/inputmethod"
install -m 0755 "$out/liblikhon.so" "$tree$libdir/fcitx5/liblikhon.so"
install -m 0644 "$out/likhon.conf" "$tree/usr/share/fcitx5/addon/likhon.conf"
install -m 0644 "$out/likhon.inputmethod.conf" "$tree/usr/share/fcitx5/inputmethod/likhon.conf"

sed "s/@RPM_VERSION@/$rpm_version/g" "$here/fcitx5-likhon.spec.in" >"$top/SPECS/fcitx5-likhon.spec"
rpmbuild -bb --define "_topdir $top" "$top/SPECS/fcitx5-likhon.spec"

shopt -s nullglob
rpms=("$top"/RPMS/*/*.rpm)
[ ${#rpms[@]} -gt 0 ] || {
	echo "rpmbuild produced no rpm" >&2
	exit 1
}
mkdir -p "$product"
cp "${rpms[@]}" "$product"/
"$here/write-sums.sh" "$version"
for f in "${rpms[@]}"; do
	pkg="$product/${f##*/}"
	echo "built $pkg ($(stat -c %s "$pkg") bytes)"
	rpm -qip "$pkg" | sed -n '1,12p'
done
