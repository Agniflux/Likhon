#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Checks a built APK before anyone gets it: no permissions, not debuggable, a valid signature, 16 KB alignment, the
# files that must be inside, no UniJoy, and its size.
#   ./check-apk.sh <file.apk>
set -euo pipefail
apk="${1:?usage: check-apk.sh <file.apk>}"
repo="$(cd "$(dirname "$0")/../.." && pwd)"
tools="$(ls -d "${ANDROID_HOME:?}"/build-tools/* | sort -V | tail -1)"
fail() { echo "check-apk: $1" >&2; exit 1; }

wants="$("$tools/aapt2" dump permissions "$apk" | grep -v '^package:' || true)"
[ -z "$wants" ] || fail "it asks for permissions: $wants"
"$tools/aapt2" dump badging "$apk" > /tmp/likhon-badging.$$
trap 'rm -rf "/tmp/likhon-badging.$$" "${out:-}"' EXIT
if grep -q application-debuggable "/tmp/likhon-badging.$$"; then fail "it is debuggable"; fi
grep -E "^(package|minSdkVersion|targetSdkVersion|native-code)" "/tmp/likhon-badging.$$"

"$tools/apksigner" verify --verbose --print-certs "$apk" | grep -E "^Verifies|Verified using v[23]|certificate (DN|SHA-256)"
"$tools/zipalign" -c -P 16 4 "$apk" || fail "it is not aligned for 16 KB pages"

out="$(mktemp -d)"
unzip -q "$apk" -d "$out"
for abi in arm64-v8a armeabi-v7a x86_64; do
  [ -f "$out/lib/$abi/liblikhon_jni.so" ] || fail "no engine for $abi"
done
# Every loadable part of every library sits on a 16 KB boundary.
python3 -I - "$out"/lib/*/*.so <<'PY' || fail "a library is not aligned for 16 KB pages"
import struct, sys
bad = False
for path in sys.argv[1:]:
    b = open(path, 'rb').read()
    wide = b[4] == 2
    at, = struct.unpack_from('<Q' if wide else '<I', b, 32 if wide else 28)
    size, count = struct.unpack_from('<HH', b, 54 if wide else 42)
    aligns = []
    for i in range(count):
        p = at + i * size
        if struct.unpack_from('<I', b, p)[0] == 1:
            aligns.append(struct.unpack_from('<Q' if wide else '<I', b, p + (48 if wide else 28))[0])
    print('  %s: segments aligned to %s' % ('/'.join(path.split('/')[-2:]), sorted(set(aligns))))
    bad |= not aligns or min(aligns) < 16384
sys.exit(bad)
PY
for f in words.sqlite layouts/probhat.json layouts/jatiya.json legal/agreement.en.txt legal/agreement.bn.txt legal/notices.txt; do
  [ -s "$out/assets/$f" ] || fail "assets/$f is missing"
done
cmp -s "$out/assets/words.sqlite" "$repo/Source/assets/dict/mpl/words.full.sqlite" || fail "the dictionary is not the one in Source/"
node "$repo/Source/scripts/check-unijoy-excluded.mjs" "$out"
size="$(stat -c %s "$apk")"
echo "check-apk: $size bytes"
[ "$size" -gt 10000000 ] && [ "$size" -lt 20000000 ] || fail "the size is not between 10 and 20 MB"
echo "check-apk: all good"
