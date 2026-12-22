#!/usr/bin/env bash
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
# Types into a GTK text box through a real Fcitx5 daemon with the Likhon addon, on a virtual display.
#   ./tests/fcitx5-typing.sh       (install likhon-common and fcitx5-likhon first)
# No admin rights and nothing in your home folder: settings and words live in a temporary folder.
set -uo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
work="$(mktemp -d)"
trap 'fcitx5-remote -e >/dev/null 2>&1 || true; kill $(jobs -p) 2>/dev/null || true; rm -rf "$work"' EXIT

export XDG_CONFIG_HOME="$work/config" XDG_DATA_HOME="$work/data"
mkdir -p "$XDG_CONFIG_HOME/likhon" "$XDG_CONFIG_HOME/fcitx5" "$XDG_DATA_HOME"
printf '2026-11-21' >"$XDG_CONFIG_HOME/likhon/agreement"
cat >"$XDG_CONFIG_HOME/fcitx5/profile" <<'EOF'
[Groups/0]
Name=Default
Default Layout=us
DefaultIM=likhon

[Groups/0/Items/0]
Name=keyboard-us
Layout=

[Groups/0/Items/1]
Name=likhon
Layout=

[GroupOrder]
0=Default
EOF

export DISPLAY=:97
Xvfb :97 -screen 0 800x600x24 >/dev/null 2>&1 &
sleep 1
eval "$(dbus-launch --sh-syntax)"
export GTK_IM_MODULE=fcitx XMODIFIERS=@im=fcitx
# The agreement dialog is not part of this test; the file above is enough for the normal checks.
export LIKHON_AGREEMENT=/nonexistent

fcitx5 -d --replace >"$work/fcitx5.log" 2>&1
sleep 2
if ! grep -q 'Loaded addon likhon' "$work/fcitx5.log"; then
	echo "FAIL  Fcitx5 did not load the Likhon addon"
	tail -20 "$work/fcitx5.log"
	exit 1
fi
set_im() { dbus-send --session --print-reply --dest=org.fcitx.Fcitx5 /controller \
	org.fcitx.Fcitx.Controller1.SetCurrentIM string:likhon >/dev/null 2>&1; }
set_im

norm() { python3 -c 'import sys,unicodedata; print(unicodedata.normalize("NFC", sys.argv[1]), end="")' "$1"; }
fail=0
check() { # name, got, want
	if [ "$(norm "$2")" = "$(norm "$3")" ]; then echo "PASS  $1"; else
		echo "FAIL  $1: got [$2] wanted [$3]"
		fail=1
	fi
}

entry_pid=""
start_entry() { # extra arguments for typing-entry.py
	python3 "$here/tests/typing-entry.py" "$work/text.txt" 30 "$@" &
	entry_pid=$!
	sleep 2
	if ! timeout 10 xdotool search --sync --name likhon-test windowfocus 2>/dev/null; then
		echo "FAIL  the GTK test window did not appear"
		fail=1
		return 1
	fi
	sleep 1
	set_im
	sleep 0.5
}
stop_entry() {
	kill "$entry_pid" 2>/dev/null
	wait "$entry_pid" 2>/dev/null
	entry_pid=""
}
typed() {
	xdotool type --delay 120 "$1"
	sleep 1
	cat "$work/text.txt"
}
clear_entry() {
	xdotool key ctrl+a BackSpace
	sleep 0.5
}
learned() { python3 -c 'import sqlite3,sys; c=sqlite3.connect(sys.argv[1]); print(",".join(r[0] for r in c.execute("select key from learned")))' "$XDG_DATA_HOME/likhon/user.sqlite" 2>/dev/null; }

# 1. Defaults: phonetic, suggestions, autocorrect, learning.
start_entry
check "phonetic sentence" "$(typed "ami banglay gan gai ")" "আমি বাংলায় গান গাই "
clear_entry
check "dictionary autocorrect" "$(typed "account ")" "অ্যাকাউন্ট "
clear_entry
xdotool type --delay 120 "bangla"
sleep 0.5
xdotool key Down
sleep 0.5
xdotool key space
sleep 1
got="$(cat "$work/text.txt")"
if [ "$(norm "$got")" = "$(norm "বাংলায় ")" ]; then echo "PASS  Down then Space picks another row: [$got]"; else
	echo "FAIL  Down then Space: [$got]"
	fail=1
fi
clear_entry
typed "zzqxz " >/dev/null
stop_entry
if [ -n "$(learned)" ]; then echo "PASS  a finished word is learned: [$(learned)]"; else
	echo "FAIL  nothing learned"
	fail=1
fi
dirperm="$(stat -c %a "$XDG_DATA_HOME/likhon" 2>/dev/null)"
dbperm="$(stat -c %a "$XDG_DATA_HOME/likhon/user.sqlite" 2>/dev/null)"
if [ "$dirperm" = 700 ] && [ "$dbperm" = 600 ]; then echo "PASS  words database is private"; else echo "FAIL  words database permissions: dir=[$dirperm] db=[$dbperm]"; fail=1; fi

# Focus moves away in the middle of a word: the word is typed once. Fcitx5 (or the GTK client) already commits the
# shown preedit at focus-out, so the addon must not commit it a second time.
start_entry --two
xdotool type --delay 120 "ami"
sleep 0.5
kill -USR1 "$entry_pid"
sleep 1
check "focus out in a word types it once" "$(cat "$work/text.txt")" "আমি"
stop_entry

# 2. Settings file: colon stays a colon, Bangla digits on.
printf '{"typing.visarga": false, "typing.bangla_digits": true}' >"$XDG_CONFIG_HOME/likhon/settings.json"
start_entry
check "settings file: colon and Bangla digits" "$(typed "ami 12: ")" "আমি ১২: "
# Edited while the box keeps the focus: the next word uses the new settings.
printf '{"typing.visarga": true, "typing.bangla_digits": false}' >"$XDG_CONFIG_HOME/likhon/settings.json"
check "settings file edited between words" "$(typed "12: ")" "আমি ১২: 12ঃ "
stop_entry

# 3. A password field: nothing is learned.
printf '{}' >"$XDG_CONFIG_HOME/likhon/settings.json"
before="$(learned)"
start_entry --password
typed "ami tumi " >/dev/null
stop_entry
after="$(learned)"
if [ "$before" = "$after" ]; then echo "PASS  nothing learned in a password field"; else
	echo "FAIL  learned in a password field: [$after]"
	fail=1
fi

# 4. Agreement not accepted: the engine types nothing and keys pass straight through.
rm -f "$XDG_CONFIG_HOME/likhon/agreement"
start_entry
check "no agreement: keys pass through" "$(typed "ami ")" "ami "
stop_entry

[ "$fail" = 0 ] && echo "PASS" || {
	echo "FAILED"
	exit 1
}
