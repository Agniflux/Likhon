# Likhon for Linux (IBus and Fcitx5)

An IBus engine written in C and a Fcitx5 addon written in C++, both around the Rust typing engine
(`Source/crates/likhon-ffi`). The shared data is in `likhon-common`. Packages: `likhon-common` and `ibus-likhon`
for Debian and Ubuntu (`.deb`) and Fedora (`.rpm`), and `fcitx5-likhon` for Fedora (`.rpm`).
A pre-release version uses a tilde in the RPM file names: `0.2.1-alpha.1` becomes `0.2.1~alpha.1`.

| File | What |
| --- | --- |
| `ibus-engine/likhon-ibus.c` | The engine: keys in, preedit and committed text out, the suggestion list (IBus lookup table) |
| `ibus-engine/likhon.xml.in` | The IBus component file (the engine's name, language, symbol) |
| `build.sh` | Builds `out/ibus-engine-likhon` (needs a C compiler, pkg-config, `libibus-1.0-dev` on Debian and Ubuntu or `ibus-devel` on Fedora, Rust) |
| `stage-common.sh` | Stages the shared dictionary, agreement, delete command, and licences under `/usr`. |
| `stage-tree.sh` | Stages the IBus engine and component file. |
| `build-deb.sh` | Builds `likhon-common` and `ibus-likhon` into `Product/Linux/` (needs `dpkg-dev`) |
| `ibus-likhon.spec.in` | The IBus RPM spec; `build-rpm.sh` fills in the version |
| `build-rpm.sh` | Builds the common and IBus RPMs into `Product/Linux/` (needs `rpm-build` and `redhat-rpm-config`) |
| `fcitx5/likhon.cpp` | The Fcitx5 addon: keys in, preedit and committed text out, the suggestion list |
| `build-fcitx5.sh` | Builds `out-fcitx5/liblikhon.so` (needs `fcitx5-devel`, CMake, a C++20 compiler, Rust) |
| `fcitx5-likhon.spec.in` | The Fcitx5 RPM spec; `build-rpm-fcitx5.sh` fills in the version |
| `build-rpm-fcitx5.sh` | Builds the Fcitx5 RPM into `Product/Linux/` |
| `write-sums.sh` | Writes `Product/Linux/SHA256SUMS.txt` for the packages in the folder |
| `tests/headless-typing.sh` | Types through a real `ibus-daemon` into a GTK box on a virtual display |
| `tests/fcitx5-typing.sh` | Types through a real Fcitx5 daemon into a GTK box on a virtual display |

## Using it

In the folder with the downloaded packages:

```sh
sha256sum -c SHA256SUMS.txt
```

IBus on Debian and Ubuntu:

```sh
sudo dpkg -i likhon-common_<version>_all.deb ibus-likhon_<version>_amd64.deb
```

IBus on Fedora:

```sh
sudo dnf install ./likhon-common-<version>-1.fc44.noarch.rpm ./ibus-likhon-<version>-1.fc44.x86_64.rpm
```

Fcitx5 on Fedora:

```sh
sudo dnf install ./likhon-common-<version>-1.fc44.noarch.rpm ./fcitx5-likhon-<version>-1.fc44.x86_64.rpm
```

For IBus: Settings > Keyboard > Input Sources > + > Bangla > Likhon (GNOME), or `ibus-setup` on other desktops. If it
does not show, `ibus restart` or log out and in. For Fcitx5: add Likhon in the Fcitx5 configuration and restart Fcitx5.

To remove it: `sudo apt remove likhon-common` (Debian and Ubuntu) or `sudo dnf remove likhon-common` (Fedora), which
also removes `ibus-likhon` and `fcitx5-likhon`. Learned words stay in your home folder; run `likhon-delete-words`
before removing `likhon-common` to delete them.

## Settings

There is no settings window yet. The engines read `~/.config/likhon/settings.json`, the same names as the Windows
app's `settings.json`, and re-read it when a text box gets focus or a new word starts, if the file changed. Missing keys keep the defaults.

```json
{
  "layout": "phonetic",
  "typing.suggestions": true,
  "typing.autocorrect": true,
  "typing.preselect": "dict",
  "typing.number_pick": false,
  "typing.learn": true,
  "typing.bangla_digits": false,
  "typing.dari": true,
  "typing.visarga": true
}
```

`layout` is `phonetic`, `probhat` or `jatiya`. Suggestions and autocorrect work with `phonetic` only.

## What it keeps

- Your learned words and "my words": `~/.local/share/likhon/user.sqlite` (this user only). Words are learned only
  when a word ends, only Bangla letters, and **never in password or PIN fields** (IBus and Fcitx5 tell the engine which
  fields those are). Turn it off with `"typing.learn": false`; delete the file to forget everything.
- Nothing else is stored, and nothing is sent anywhere.

## Tested

Ubuntu 24.04 (WSL), IBus 1.5.29, a GTK 3 text box on a virtual X display: the phonetic sentence, dictionary
autocorrect, Down then Space picking another row, learning, the settings file (colon, Bangla digits, Probhat) and
a password box. The installed `.deb` passes the same run.

In a Fedora 44 container with IBus 1.5.34: the source build, the installed `.rpm` and the headless typing test pass.
In a Fedora 44 container with Fcitx5 5.1.23: the addon source build, the installed `.rpm` and `tests/fcitx5-typing.sh` pass.

Ubuntu 24.04 with IBus 1.5.29 and Fcitx5 5.1.7 (2026-12-22): the IBus test from the build folder and from the installed
`likhon-common` and `ibus-likhon` `.deb`s, an upgrade from the single 0.2.1 `.deb`, and the Fcitx5 addon built from
source and installed by hand with `tests/fcitx5-typing.sh`. Both tests check that moving the focus away in the middle
of a word types it exactly once.

## Not done or not checked

- Wayland, KDE, Qt apps, Firefox and Chrome, and a real look at the candidate window.
- A settings window; layouts other than Probhat and Jatiya (the rest are library items on Windows).
- Alt+Backspace to delete a word, the English-word candidate, and next-word predictions.
- Number keys are wired (Settings, `typing.number_pick`) but only unit-tested, not typed through IBus.
- A Fcitx5 package for Debian and Ubuntu: planned for every version after 0.2.2 (`fcitx5-likhon_<version>_amd64.deb`,
  built on Ubuntu 24.04, needing `likhon-common` like `ibus-likhon`, tested by `tests/fcitx5-typing.sh` in CI, and
  checked on Kubuntu with Plasma on Wayland).
- arm64 packages and signing; the RPMs are unsigned and no dnf repository exists yet.
