#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Builds the ibus-likhon and likhon-common RPMs (Release 1%{?dist}) from the engine built by ./build.sh.
#   ./build-rpm.sh            output: Product/Linux/
# Needs: rpm-build and redhat-rpm-config (rpmbuild). Run ./build.sh first. Both packages install only system files
# under /usr (the engine, its IBus component file, the shared dictionary, agreement and licence files); they write
# nothing to a person's home folder.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
out="$here/out"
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

[ -x "$out/ibus-engine-likhon" ] || {
	echo "run ./build.sh first" >&2
	exit 1
}
command -v rpmbuild >/dev/null 2>&1 || {
	echo "install rpm-build" >&2
	exit 1
}

mkdir -p "$top"/{BUILD,BUILDROOT,RPMS,SOURCES,SPECS,SRPMS}
common="$top/SOURCES/tree-common"
ibus="$top/SOURCES/tree-ibus"
mkdir -p "$common" "$ibus"
"$here/stage-common.sh" "$common"
"$here/stage-tree.sh" "$ibus"

# Two packages: the data both engines share, and the IBus engine itself.
sed "s/@RPM_VERSION@/$rpm_version/g" "$here/likhon-common.spec.in" >"$top/SPECS/likhon-common.spec"
sed "s/@RPM_VERSION@/$rpm_version/g" "$here/ibus-likhon.spec.in" >"$top/SPECS/ibus-likhon.spec"
rpmbuild -bb --define "_topdir $top" "$top/SPECS/likhon-common.spec"
rpmbuild -bb --define "_topdir $top" "$top/SPECS/ibus-likhon.spec"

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
