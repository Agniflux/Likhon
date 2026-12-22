<a id="top"></a>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/home.svg"><img src=".github/readme/light/home.svg" width="1200" alt="লিখি ইচ্ছেমতো. Free Bangla keyboard for Windows, Mac and Linux: type amar sOnar bangla and get আমার সোনার বাংলা"></picture></p>

<p align="center">
<a href="https://likhon.agniflux.com/windows"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/get-windows.svg"><img src=".github/readme/light/get-windows.svg" width="262" alt="Download for Windows"></picture></a>
<a href="https://likhon.agniflux.com/macos"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/get-macos.svg"><img src=".github/readme/light/get-macos.svg" width="262" alt="Download for Mac"></picture></a>
<a href="https://likhon.agniflux.com/linux"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/get-linux.svg"><img src=".github/readme/light/get-linux.svg" width="262" alt="Download for Linux"></picture></a>
</p>

<p align="center">
<a href="#downloads">All files and checksums</a> · <a href="#build">Build from source</a> · <a href="https://likhon.agniflux.com/tools">Try the tools in your browser</a>
</p>

<div align="center">

![Version 0.2.2](https://img.shields.io/badge/version-0.2.2-2747C4?style=flat-square)
![Alpha](https://img.shields.io/badge/status-alpha-8A5200?style=flat-square)
[![MPL-2.0](https://img.shields.io/badge/license-MPL--2.0-1F7A4D?style=flat-square)](LICENSE)
![Windows](https://img.shields.io/badge/Windows-10%20%7C%2011-5B6474?style=flat-square)
![macOS](https://img.shields.io/badge/macOS-13%2B-5B6474?style=flat-square&logo=apple&logoColor=white)
![Linux](https://img.shields.io/badge/Linux-IBus%20%7C%20Fcitx5-5B6474?style=flat-square&logo=linux&logoColor=white)
![Rust](https://img.shields.io/badge/engine-Rust-1B2230?style=flat-square&logo=rust&logoColor=white)
[![Build Linux and macOS](https://img.shields.io/github/actions/workflow/status/Agniflux/Likhon/build-unix.yml?style=flat-square&label=build)](https://github.com/Agniflux/Likhon/actions/workflows/build-unix.yml)

<picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/wand-sparkles.svg"><img src=".github/readme/light/icons/wand-sparkles.svg" width="16" height="16" alt=""></picture> [Features](#features) · <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/download.svg"><img src=".github/readme/light/icons/download.svg" width="16" height="16" alt=""></picture> [Install](#install) · <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/file-down.svg"><img src=".github/readme/light/icons/file-down.svg" width="16" height="16" alt=""></picture> [Downloads](#downloads) · <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/code.svg"><img src=".github/readme/light/icons/code.svg" width="16" height="16" alt=""></picture> [Build](#build) · <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/palette.svg"><img src=".github/readme/light/icons/palette.svg" width="16" height="16" alt=""></picture> [Design](#design) · <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/hand-heart.svg"><img src=".github/readme/light/icons/hand-heart.svg" width="16" height="16" alt=""></picture> [Credits](#credits)

</div>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/promises.svg"><img src=".github/readme/light/promises.svg" width="1200" alt="Private. Portable on Windows, with no install and no admin rights. Free for everyone. Your layout."></picture></p>

> [!IMPORTANT]
> Everything in Likhon is **alpha**: it works and we use it, and it still has rough edges. What is not done yet is in
> [ENHANCEMENTS.md](ENHANCEMENTS.md). The Mac version has never been run on a real Mac.

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/play.svg"><img src=".github/readme/light/icons/play.svg" width="20" height="20" alt=""></picture> See it in action

Free Bangla typing. You write English letters (`ami`) and Likhon gives you Bangla (আমি), shows spelling suggestions as
you type, and learns the words you use. There is no account, no tracking and no paid tier, and the same Rust typing
engine runs on all three systems and in the browser tools on the website.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/on-screen.svg"><img src=".github/readme/light/on-screen.svg" width="1200" alt="It looks like this on your screen: a small bar shows বাংলা or English, and suggestions fix বিগ্যান to বিজ্ঞান"></picture></p>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/steps.svg"><img src=".github/readme/light/steps.svg" width="1200" alt="Start typing Bangla in a minute: download one file, press F12, type in any app"></picture></p>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/numbers.svg"><img src=".github/readme/light/numbers.svg" width="1200" alt="836,000 words in the dictionary; 3 systems; 0 bytes of your typing sent anywhere"></picture></p>

<a id="features"></a>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/wand-sparkles.svg"><img src=".github/readme/light/icons/wand-sparkles.svg" width="20" height="20" alt=""></picture> Everything you need to write Bangla

| Feature | What it does |
| --- | --- |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/phonetic.svg"><img src=".github/readme/light/icons/phonetic.svg" width="16" height="16" alt=""></picture>&nbsp;**Phonetic typing** | Avro-style rules. `ami` gives আমি, `bangladesh` gives বাংলাদেশ, `.` gives ।, and `..` gives a full stop. The word you are typing stays underlined until it ends. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/list.svg"><img src=".github/readme/light/icons/list.svg" width="16" height="16" alt=""></picture>&nbsp;**Suggestions** | A list under the word, from a built-in dictionary of about 836,000 words, with common slips fixed as you type (`account` becomes অ্যাকাউন্ট). Easily confused letters (ি and ী, স, শ and ষ) are offered as spellings. `Space` types the selected row; `Up`, `Down` and `Enter` choose another. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/keyboard.svg"><img src=".github/readme/light/icons/keyboard.svg" width="16" height="16" alt=""></picture>&nbsp;**Fixed layouts** | Probhat and Jatiya, typed by key position. On Windows, more layouts and themes (UniJoy, Khipro, Munir, Avro Easy) are added from the library with one click. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/user.svg"><img src=".github/readme/light/icons/user.svg" width="16" height="16" alt=""></picture>&nbsp;**Your words** | Finished words are remembered on your computer so they come up first next time, and are never learned in password fields. On Windows you can see, export and delete them, and Likhon can predict the next word. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/bangla-digits.svg"><img src=".github/readme/light/icons/bangla-digits.svg" width="16" height="16" alt=""></picture>&nbsp;**Digits and punctuation** | Bangla or Latin digits, and a choice for what `:` types (a visarga ঃ or a plain colon). |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/legacy-mark.svg"><img src=".github/readme/light/icons/legacy-mark.svg" width="16" height="16" alt=""></picture>&nbsp;**Old fonts and encodings**<br>*Windows* | Convert between Unicode and Bijoy or Proshika in both directions, type straight into an old font, or convert text you already have with one shortcut. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/wrench.svg"><img src=".github/readme/light/icons/wrench.svg" width="16" height="16" alt=""></picture>&nbsp;**Tools**<br>*Windows* | The converter, a cleaner for pasted text, Taka in words, Bangla numbers and dates, "How do I type this word?", a symbol palette, an on-screen keyboard and a printable layout chart. The same tools run in the browser at likhon.agniflux.com with no text sent anywhere. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/smile.svg"><img src=".github/readme/light/icons/smile.svg" width="16" height="16" alt=""></picture>&nbsp;**Emoji by name**<br>*Windows* | `:hashi:` or `:smile:` gives 😀. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/list-checks.svg"><img src=".github/readme/light/icons/list-checks.svg" width="16" height="16" alt=""></picture>&nbsp;**Windows keyboard list**<br>*Windows* | Add Likhon to `Win` + `Space` from any copy, so it works in every app and shows its own suggestions. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/palette.svg"><img src=".github/readme/light/icons/palette.svg" width="16" height="16" alt=""></picture>&nbsp;**Themes and languages**<br>*Windows* | Default, Paper and Green, each light and dark, and an English and Bangla interface that switches at once. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/wifi-off.svg"><img src=".github/readme/light/icons/wifi-off.svg" width="16" height="16" alt=""></picture>&nbsp;**Offline by default** | Likhon uses the internet only when you ask it to (check for updates, open the library, download the dictionary, donate words). No telemetry and no background connections. |

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/layout.svg"><img src=".github/readme/light/icons/layout.svg" width="20" height="20" alt=""></picture> One engine, everywhere

On Windows you get the full app, with a tray icon, a top bar, a suggestion window and a Settings window, as Portable
(one file, nothing to install) or an installer. On Mac it is an input method, one download for Apple Silicon and Intel.
On Linux it is an IBus engine as a `.deb` or `.rpm` package, and a Fcitx5 addon as a Fedora `.rpm`.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/platforms.svg"><img src=".github/readme/light/platforms.svg" width="1200" alt="One Rust typing engine shared by the Windows app, the Mac and Linux input methods and the website"></picture></p>

| System | Version | Notes |
| --- | --- | --- |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/monitor.svg"><img src=".github/readme/light/icons/monitor.svg" width="16" height="16" alt=""></picture>&nbsp;**Windows** | 10 and 11, 64-bit | Portable (`likhon.exe`) or the installer |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/command.svg"><img src=".github/readme/light/icons/command.svg" width="16" height="16" alt=""></picture>&nbsp;**macOS** | 13 (Ventura) or later | Apple Silicon and Intel, one `.dmg` |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/terminal.svg"><img src=".github/readme/light/icons/terminal.svg" width="16" height="16" alt=""></picture>&nbsp;**Linux** | IBus 1.5 or later; Fcitx5 5.1 or later on Fedora | 64-bit Intel or AMD. The `.deb` needs glibc 2.31 or later (Ubuntu 20.04 or Debian 11 and newer); tested on Ubuntu 24.04. The `.rpm` is built and tested in a Fedora 44 container. The Fcitx5 addon is Fedora RPM only for now. |

<a id="install"></a>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/download.svg"><img src=".github/readme/light/icons/download.svg" width="20" height="20" alt=""></picture> Install in a minute

Pick your system. Each one opens to the steps.

<details open>
<summary><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/monitor.svg"><img src=".github/readme/light/icons/monitor.svg" width="20" height="20" alt=""></picture> <b>Windows</b></summary>

1. Download **Portable** (`likhon.exe`, one file) or **Full** (the installer) from likhon.agniflux.com.
2. Portable: put `likhon.exe` anywhere, a folder or a USB stick, and run it. It keeps its settings and your words
   beside it. Full: run the installer and choose *just me* or *everyone on this PC*. The installer is offline and
   downloads nothing. *Everyone* asks for administrator permission once; Likhon's own typing never needs it.
3. Windows may show "Windows protected your PC" for a new app that few people have run. Click **More info**, then
   **Run anyway**.

Then `F12` switches between Bangla and English. The tray icon shows which is on, and double-clicking it opens the top bar.
`Up` and `Down` move in the suggestion list, `Space` or `Enter` type the selected word, `Esc` closes the list. To type
from the Windows keyboard list, open Settings › General and add the Likhon keyboard; Windows asks for administrator
permission once, because it only reads keyboards from a system folder. Likhon cannot type into windows running as
administrator; that is a Windows rule. Tools are under `Ctrl` + `Alt` + `T`.

</details>

<details>
<summary><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/command.svg"><img src=".github/readme/light/icons/command.svg" width="20" height="20" alt=""></picture> <b>Mac</b></summary>

1. Open the `.dmg` and then **Install Likhon.pkg**. This build is not signed with an Apple Developer ID yet, so macOS
   may say it cannot be opened. Control-click the file, choose **Open**, then **Open** again. Or go to System Settings →
   Privacy & Security and choose **Open Anyway**.
2. Type your Mac password when asked, then log out and back in.
3. System Settings → Keyboard → Input Sources → **Edit…** → **+** → Bangla → **Likhon**.

Switch with the Input menu in the menu bar, or `Control` + `Space`. Apps that cannot show a word being typed (some
terminals, Google Docs, Electron apps) may need more work.

</details>

<details>
<summary><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/terminal.svg"><img src=".github/readme/light/icons/terminal.svg" width="20" height="20" alt=""></picture> <b>Linux</b></summary>

Download every file from the Linux artifact, then check them:

```sh
sha256sum -c SHA256SUMS.txt
```

On Debian and Ubuntu with IBus:

```sh
sudo dpkg -i likhon-common_<version>_all.deb ibus-likhon_<version>_amd64.deb
```

On Fedora with IBus:

```sh
sudo dnf install ./likhon-common-<version>-1.fc44.noarch.rpm ./ibus-likhon-<version>-1.fc44.x86_64.rpm
```

On Fedora with Fcitx5:

```sh
sudo dnf install ./likhon-common-<version>-1.fc44.noarch.rpm ./fcitx5-likhon-<version>-1.fc44.x86_64.rpm
```

For IBus, log out and back in, or run `ibus restart`. Add **Likhon** under Settings → Keyboard → Input Sources → **+** →
Bangla (GNOME), or run `ibus-setup` on other desktops. It needs IBus; on Debian and Ubuntu, `im-config -n ibus` makes
IBus your input method. Fedora Workstation uses IBus by default. Switch with `Super` + `Space`.

For Fcitx5, add **Likhon** in the Fcitx5 configuration and restart Fcitx5.

The word you are typing is underlined. `Up` and `Down` move in the suggestion list, `Space` types the selected word,
`Enter` types it without a space, `Esc` drops the word and `Backspace` takes one letter off it. We have tested it on
Ubuntu 24.04 and in a Fedora 44 container with IBus 1.5; the Fcitx5 addon passes the same checks on Fedora 44.
Wayland, KDE, Qt apps, Firefox and Chrome are still to be checked.

To remove it, run `sudo apt remove likhon-common` (Debian and Ubuntu) or `sudo dnf remove likhon-common` (Fedora);
that also removes `ibus-likhon` and `fcitx5-likhon`, which depend on it. Your learned words stay in your home folder;
run `likhon-delete-words` first, while `likhon-common` is still installed, if you want them gone too.

</details>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/settings.svg"><img src=".github/readme/light/icons/settings.svg" width="20" height="20" alt=""></picture> Settings

On **Windows**, everything is in the Settings window (tray icon → Open settings). Layouts, themes, the dictionary
and library items are added from there, and only when you click.

On **Mac and Linux** there is no settings window yet. Linux reads `~/.config/likhon/settings.json`, with the same
names as the Windows app, and picks up a change the next time a text box gets focus or a new word starts:

```json
{
  "layout": "phonetic",
  "typing.suggestions": true,
  "typing.autocorrect": true,
  "typing.number_pick": false,
  "typing.learn": true,
  "typing.bangla_digits": false,
  "typing.dari": true,
  "typing.visarga": true
}
```

`layout` is `phonetic`, `probhat` or `jatiya`. Suggestions and autocorrect work with `phonetic` only. With
`typing.number_pick` on, `1` to `9` take that row of the suggestion list while you type a word. Learned words are kept
in `~/.local/share/likhon/user.sqlite`; delete the file to forget them.

<a id="downloads"></a>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/file-down.svg"><img src=".github/readme/light/icons/file-down.svg" width="20" height="20" alt=""></picture> Downloads

| System | Files you need |
| --- | --- |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/monitor.svg"><img src=".github/readme/light/icons/monitor.svg" width="16" height="16" alt=""></picture>&nbsp;**Windows** | `likhon.exe` (Portable) **or** `Likhon-Setup-<version>.exe` (the installer), from [likhon.agniflux.com](https://likhon.agniflux.com). Both carry a Likhon signature. A newer file replaces the old one and keeps your words. |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/command.svg"><img src=".github/readme/light/icons/command.svg" width="16" height="16" alt=""></picture>&nbsp;**Mac** | `Likhon-<version>-macOS.dmg`, one file for Apple Silicon and Intel |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/terminal.svg"><img src=".github/readme/light/icons/terminal.svg" width="16" height="16" alt=""></picture>&nbsp;**Debian, Ubuntu** (IBus) | `likhon-common_<version>_all.deb` **and** `ibus-likhon_<version>_amd64.deb` |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/terminal.svg"><img src=".github/readme/light/icons/terminal.svg" width="16" height="16" alt=""></picture>&nbsp;**Fedora 44** (IBus) | `likhon-common-<version>-1.fc44.noarch.rpm` **and** `ibus-likhon-<version>-1.fc44.x86_64.rpm` |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/terminal.svg"><img src=".github/readme/light/icons/terminal.svg" width="16" height="16" alt=""></picture>&nbsp;**Fedora 44** (Fcitx5) | `likhon-common-<version>-1.fc44.noarch.rpm` **and** `fcitx5-likhon-<version>-1.fc44.x86_64.rpm` |

Each Linux build includes `SHA256SUMS.txt`.

A pre-release version uses a tilde in the RPM names: `0.2.1-alpha.1` becomes `0.2.1~alpha.1`.

The Linux and Mac files are built by the **Build Linux and macOS** workflow (`.github/workflows/build-unix.yml`) when you
push a tag that starts with `v` (for example `git tag v0.2.1-alpha.1 && git push origin v0.2.1-alpha.1`). Open the run on
the Actions tab and download `likhon-linux` (the `.deb`), `likhon-linux-rpm` (IBus `.rpm`), `likhon-linux-fcitx5`
(the Fcitx5 `.rpm`) or `likhon-macos` from its Artifacts.

<a id="build"></a>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/code.svg"><img src=".github/readme/light/icons/code.svg" width="20" height="20" alt=""></picture> Building from source

You need [Rust](https://rustup.rs) (stable). Every command starts in the repository root.

```sh
git clone https://github.com/Agniflux/Likhon.git
cd Likhon/Source
cargo test -p likhon-engine -p likhon-store -p likhon-ffi     # the typing rules, on any system
```

<details>
<summary><b>Windows</b></summary>

**Windows** (MSVC toolchain, Node 20 or later):

```powershell
cd Source
cd settings-ui; npm ci; npm run build; cd ..
rustup target add i686-pc-windows-msvc
cargo build --release -p likhon-tsf                                  # the Win+Space keyboard, 64-bit
cargo build --release -p likhon-tsf --target i686-pc-windows-msvc    # and 32-bit; likhon.exe carries both
cargo build --release -p likhon                                      # likhon.exe
powershell -File scripts\make-portable.ps1                           # Portable folder in Product\Portable
powershell -File ..\Installer\build-installer.ps1                    # the installer (Inno Setup 6 or 7)
```

The app talks to `https://likhon.agniflux.com` (updates, library, dictionary), and only when you click. To build a copy
that talks to another site, for example a local one, set `LIKHON_SITE` first (`$env:LIKHON_SITE = "https://example.org"`)
or run `scripts\make-portable.ps1 -Site https://example.org -Sub other`.

</details>

<details>
<summary><b>Linux</b></summary>

**Linux** (Debian and Ubuntu: `build-essential`, `pkg-config`, `libibus-1.0-dev`, `dpkg-dev`; Fedora: `gcc`, `gcc-c++`,
`make`, `pkgconf-pkg-config`, `ibus-devel`, `fcitx5-devel`, `cmake`, `rpm-build`, `redhat-rpm-config`, `rust`, `cargo`):

```sh
cd Linux
./build.sh                        # out/ibus-engine-likhon
./tests/headless-typing.sh        # IBus typing test on a virtual display
./build-deb.sh                    # Product/Linux/likhon-common_... and ibus-likhon_...
./build-rpm.sh                    # Product/Linux/likhon-common-... and ibus-likhon-...
./build-fcitx5.sh                 # out-fcitx5/liblikhon.so
./build-rpm-fcitx5.sh             # Product/Linux/fcitx5-likhon-...
./tests/fcitx5-typing.sh          # Fcitx5 typing test on a virtual display (installed packages)
```

Run `build-deb.sh` on Debian or Ubuntu and the RPM scripts on Fedora; each writes `Product/Linux/SHA256SUMS.txt` for
the packages in that folder. On Fedora, the `rust` and `cargo` packages are enough; you do not need rustup. The RPMs'
`.fc44` comes from the Fedora release they are built on.

The IBus test also needs, on Debian and Ubuntu: `ibus`, `ibus-gtk3`, `xvfb`, `xdotool`, `dbus-x11`, `python3-gi` and
`gir1.2-gtk-3.0`; on Fedora: `ibus`, `ibus-gtk3`, `xorg-x11-server-Xvfb`, `xdotool`, `dbus-x11`, `python3-gobject`,
`gtk3` and `setxkbmap`. `LIKHON_INSTALLED=1 ./tests/headless-typing.sh` runs it against the installed packages instead
of the build folder. The Fcitx5 test runs against the installed `likhon-common` and `fcitx5-likhon` and also needs
`fcitx5`, `fcitx5-gtk`, `xorg-x11-server-Xvfb`, `xdotool`, `dbus-x11`, `dbus-tools`, `python3-gobject` and `gtk3`.

</details>

<details>
<summary><b>Mac</b></summary>

**Mac** (Xcode command line tools):

```sh
cd Mac
./build-mac.sh                    # Product/Mac/Likhon-<version>-macOS.dmg
```

The Mac code was written without a Mac to run it on, so expect the first build to need fixes. Read `Mac/README.md`.

</details>

<a id="design"></a>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/palette.svg"><img src=".github/readme/light/icons/palette.svg" width="20" height="20" alt=""></picture> Design

Likhon's look comes from one set of tokens, `Reference/design-tokens.json`, used by the Settings window, the native
windows and the installer alike: warm paper and ink, one blue for what is on or clickable, amber for warnings, and a
duotone icon set. **Hind Siliguri** is the typeface for Bangla and Latin text.

- **Light**: accent blue `#2747C4` (hover `#1F3AA6`, soft ground `#E6EBFB`) on `#FBF9F4` paper with `#FFFFFF` cards,
  `#1B2230` text, `#5B6474` secondary text and `#E3DED3` outlines.
- **Dark**: accent `#8FA6FF` on `#151922`, with `#1C212C` cards, `#E8EBF2` text and `#2E3544` outlines.
- Warnings are amber (`#8A5200`, `#F2B24A` in dark), errors red (`#C2362B`) and success green (`#1F7A4D`), each with a
  soft ground for pills and notices.

`Reference/` holds a snapshot of the tokens, the icon set and the artwork the builds read, so this repository builds
on its own.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/colours.svg"><img src=".github/readme/light/colours.svg" width="1200" alt="The Likhon colour tokens, light and dark"></picture></p>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/columns.svg"><img src=".github/readme/light/icons/columns.svg" width="20" height="20" alt=""></picture> Project structure

```
Source/
  Cargo.toml                 the Rust workspace
  crates/
    likhon-engine/           the typing engine, pure logic with no I/O
      src/lib.rs               phonetic typing, one key at a time
      src/fixed.rs             fixed layouts (Probhat, Jatiya, ...) from JSON files
      src/proshika.rs          Bijoy and Proshika conversion tables
      src/mit/                 Khipro, from the Khipro team's MIT input-method file
      src/emoji/, tools.rs     emoji by name; Taka, numbers and dates, the cleaner
    likhon-store/            the dictionary (read-only SQLite), your words, and the suggestion ranking
    likhon-ffi/              a C interface for Mac and Linux: one session per text field (include/likhon.h)
    likhon-wasm/             the engine as WebAssembly, for the website's browser tools
  app/                       likhon.exe (Windows): agent.rs (keyboard hook), topbar.rs, suggest.rs, osk.rs,
                             settings_app.rs (the Settings window host), online.rs and net.rs (the only network code)
  tsf/                       likhon_tsf.dll, the Win+Space keyboard
  settings-ui/               the Settings window (TypeScript, built to dist/ and embedded in the exe)
  assets/                    fonts, icons, layouts, themes, the dictionary and licence texts
  shared/                    the text library (English source, Bangla marked for review), schemas, icon export
  scripts/                   build, conversion and measuring scripts
Linux/                       the IBus engine in C, the Fcitx5 addon in C++, shared data, and the packages
Mac/                         the InputMethodKit app in Swift and the .dmg
Installer/                   the Windows installer (Inno Setup) and its licence text
Reference/                   the design snapshot (see Design)
```

Notes for contributors:

- **The engine is the product.** Every typing rule lives in `likhon-engine` and is covered by tests; the Windows hook,
  the Windows keyboard, the Mac input method and the Linux engine only pass keys in and show what comes back. Run the
  tests before you send a change to it.
- **Words, not keystrokes, are what is learned.** Nothing you type is stored or logged. A word is learned only when it
  ends, only if it is Bangla letters, and never in a password field.
- **All text goes through the text library** in `Source/shared/text/`, English first. Bangla is reviewed by a native
  speaker before it is called reviewed.
- **Mac and Linux share one Rust layer** (`likhon-ffi`), which holds the word being typed and returns the text to
  insert and the text to underline. The shells in `Mac/` and `Linux/` are thin on purpose.

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/book-open.svg"><img src=".github/readme/light/icons/book-open.svg" width="20" height="20" alt=""></picture> The dictionary

`Source/assets/dict/mpl/words.full.sqlite` is the dictionary the apps ship: about 836,000 words (the 159,380 words of the Avro
Keyboard word list and 676,678 more), 737 suffixes and 2,222 autocorrect entries, all under the MPL-2.0, with their sources
in `SOURCE.md`. `words.sqlite` beside it is the Avro-only part (159,380 words); the build scripts use `words.full.sqlite`
when it exists and fall back to the smaller file when it does not.

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/shield-check.svg"><img src=".github/readme/light/icons/shield-check.svg" width="20" height="20" alt=""></picture> Privacy

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/privacy.svg"><img src=".github/readme/light/privacy.svg" width="1200" alt="Your typing stays on your computer: from your keyboard to Likhon on your PC to the app you type in, never to the internet"></picture></p>

What you type stays on your computer. It is not sent anywhere and not written to a log. Likhon uses the internet only
when you ask it to, and it does nothing in the background.

<a id="credits"></a>

## <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/icons/hand-heart.svg"><img src=".github/readme/light/icons/hand-heart.svg" width="20" height="20" alt=""></picture> Credits

Likhon is developed by [Agniflux Enterprise](https://www.agniflux.com), Dhaka. Likhon's own code is under the
[Mozilla Public License 2.0](LICENSE).

The Fedora version (the `.rpm` packages, the shared `likhon-common` package and the Fcitx5 addon) was built by
**Ashik** ([ashik-maybe](https://github.com/ashik-maybe)).

It stands on other people's work, each under its own license: **Avro Keyboard** (OmicronLab, MPL-2.0) for the word
list, autocorrect list, layouts and themes in `Source/assets/`, each folder with its own `LICENSE` and `SOURCE.md`;
**okkhor** (MIT) for the phonetic rules; **Khipro** (MIT); **Hind Siliguri** (Indian Type Foundry, SIL OFL 1.1) for the
typeface; and Rust crates, mostly MIT or Apache-2.0, listed in the app's *About* page (`Source/assets/licenses/`).
Product and brand names belong to their owners, and Likhon is not made or endorsed by them.

<p align="center"><a href="https://likhon.agniflux.com"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/dark/start.svg"><img src=".github/readme/light/start.svg" width="1200" alt="Start typing Bangla at likhon.agniflux.com"></picture></a></p>

<div align="center">

**Likhon** · by [Agniflux Enterprise](https://www.agniflux.com), Dhaka · [MPL-2.0](LICENSE) · [Website](https://likhon.agniflux.com) · [News](https://likhon.agniflux.com/news) · [Support](https://likhon.agniflux.com/support)

<sub>The pictures and icons in this README are drawn from Likhon's own design files by <code>.github/readme/make-art.py</code>.</sub>

[↑ Back to top](#top)

</div>
