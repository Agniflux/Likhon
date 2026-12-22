#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Stages the files Likhon's input-method packages share: the first-run agreement with its text and helper, the
# command that deletes learned words, the dictionary with its licence, and the project's licence notices.
#   ./stage-common.sh ROOT      fills ROOT/usr, for build-deb.sh and the RPM build.
# Nothing here is built: run it at any time. ROOT/DEBIAN and the other packaging files stay with the caller.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../Source"
root="${1:?usage: stage-common.sh ROOT}"

install -d "$root/usr/bin" "$root/usr/share/likhon" "$root/usr/libexec/likhon" \
	"$root/usr/share/licenses/likhon-common" "$root/usr/share/doc/likhon-common"

# The first-run agreement (shown once, by the engine), its text, and the command that deletes learned words.
install -m 0755 "$here/ibus-engine/likhon-agreement" "$root/usr/libexec/likhon/likhon-agreement"
install -m 0755 "$here/ibus-engine/likhon-delete-words" "$root/usr/bin/likhon-delete-words"
for l in en bn; do
	sed -e '1s/^\xEF\xBB\xBF//' -e 's/\r$//' "$src/assets/legal/eula.$l.txt" >"$root/usr/share/likhon/agreement.$l.txt"
	chmod 0644 "$root/usr/share/likhon/agreement.$l.txt"
done

# The dictionary (read-only SQLite, MPL-2.0, from Avro Keyboard's word list and ours) with its licence and source note.
dict="$src/assets/dict/mpl"
# words.full.sqlite (the enlarged list, in git since 2026-11-21) wins over the Avro-only words.sqlite when it exists.
words="$dict/words.sqlite"
[ -f "$dict/words.full.sqlite" ] && words="$dict/words.full.sqlite"
install -m 0644 "$words" "$root/usr/share/likhon/words.sqlite"
install -m 0644 "$dict/LICENSE" "$root/usr/share/likhon/LICENSE"
install -m 0644 "$dict/SOURCE.md" "$root/usr/share/likhon/SOURCE.md"

# The licence texts and the source offer, installed the same way for every engine that depends on this package.
install -m 0644 "$here/../LICENSE" "$root/usr/share/licenses/likhon-common/LICENSE"
for f in NOTICE NOTICES.md; do install -m 0644 "$here/../$f" "$root/usr/share/licenses/likhon-common/$f"; done
for f in NOTICE.txt avro-keyboard-MPL-2.0.txt khipro-MIT.txt unicode-cldr.txt rust-crates.txt; do install -m 0644 "$src/assets/licenses/$f" "$root/usr/share/licenses/likhon-common/$f"; done
install -m 0644 "$here/../SOURCE-OFFER.txt" "$root/usr/share/doc/likhon-common/SOURCE-OFFER.txt"
