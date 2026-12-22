#!/usr/bin/env python3
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
"""A one-line GTK text box for the headless typing test. Writes what it holds to the file given as argument, every
time it changes, so the test can read the result. Not shipped.

    typing-entry.py OUT_FILE [SECONDS] [--password] [--two]

--password hides the text (GTK then tells the input method it is a password field).
--two adds a second box below the first; SIGUSR1 moves the focus to it, so a test can take the focus away in the
middle of a word without pressing a key the input method would see first."""
import signal
import sys

import gi

gi.require_version("Gtk", "3.0")
from gi.repository import GLib, Gtk  # noqa: E402

args = [a for a in sys.argv[1:] if not a.startswith("--")]
password = "--password" in sys.argv
two = "--two" in sys.argv
out = args[0]
seconds = int(args[1]) if len(args) > 1 else 20

win = Gtk.Window(title="likhon-test")
entry = Gtk.Entry()
if password:
    entry.set_visibility(False)
if two:
    box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
    box.pack_start(entry, False, False, 0)
    other = Gtk.Entry()
    box.pack_start(other, False, False, 0)
    win.add(box)

    def focus_other():
        other.grab_focus()
        return GLib.SOURCE_CONTINUE

    GLib.unix_signal_add(GLib.PRIORITY_DEFAULT, signal.SIGUSR1, focus_other)
else:
    win.add(entry)
win.set_default_size(400, 60)
win.connect("destroy", Gtk.main_quit)


def save(*_):
    with open(out, "w", encoding="utf-8") as f:
        f.write(entry.get_text())


entry.connect("changed", save)
win.show_all()
entry.grab_focus()
save()
GLib.timeout_add_seconds(seconds, Gtk.main_quit)
Gtk.main()
