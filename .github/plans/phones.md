# Likhon for Android, iPhone and iPad: the plan

**Status:** planned on 2026-12-24. Nothing is built yet.

Likhon runs on Windows, Mac and Linux. This plan extends it to Android (`.apk`), iPhone and iPad (`.ipa`): the same name,
design tokens, icons and way of working, with the Likhon engine always doing the typing.

- **Android:** test builds only at first. No public release and no website change.
- **iPhone and iPad:** an unsigned `.ipa` at first. The TestFlight and App Store steps are written down for later.
- Two separate work sessions build them: Android on `claude/android-keyboard`, iPhone and iPad on `claude/ios-keyboard`.

## Rules for both builds

- **It is Likhon.** The app and the keyboard are named Likhon (লিখন). No other keyboard is named in the app, its
  credits, commits or docs. All code is written for Likhon.
- **One engine.** Use `Source/crates/likhon-ffi` (interface: `include/likhon.h`) for all typing, suggestions,
  autocorrect and learned words. No second engine. It already has everything version 1 needs: `key`, `backspace`,
  `pick`, `row`, `reset`, `set_private`, `apply_settings`, `load_dictionary` and `open_user_data`.
- **No shared-file clashes.** Neither session changes `likhon-ffi`, `likhon-engine`, `likhon-store` or
  `build-unix.yml`. If the engine needs a change, stop and report it. Each session has its own folder and workflow.
- **Same features in version 1:** Phonetic, Probhat, Jatiya and plain English; a suggestion strip; Bangla and Latin
  digits; a symbols page; Shift; backspace repeat; long-press alternates; a key that switches Bangla and English;
  sliding on the space bar to move the cursor; light and dark; phone and tablet sizes, upright and sideways.
- **Not in version 1:** AI grammar, voice, swipe typing, clipboard history, one-handed mode, Bijoy or UniJoy layouts,
  themes, sync, and Likhon's online library (it needs network access, which version 1 does not ask for).
- **One look on Android, iPhone and iPad:** [phones-look.md](phones-look.md) decides every key, size and colour.
- **Design:** colours from `Reference/design-tokens.json`, icons from `Reference/design-v2/icons.js`, Hind Siliguri
  from `Source/assets/fonts`. Key labels come from `Source/assets/layouts/avro/{probhat,jatiya}.json`.
- **Dictionary:** `Source/assets/dict/mpl/words.full.sqlite` (26 MB, about 6 MB compressed).
- **Privacy:** no network access, no analytics, no log of what is typed. In password fields and fields that ask for
  no learning: call `set_private`, show no suggestions, learn nothing.
- **Legal:** show the first-run agreement (`Source/assets/legal/eula.*.txt`) in the setup app and ship the same notices
  as the Mac build. The agreement may not mention phones: report that to the owner, do not rewrite it.
- **Text:** English and Bangla. Mark new Bangla "needs review". No GPL code. Check new dependencies' licences and
  list them in `NOTICES.md`.
- **Version** comes from `Source/Cargo.toml`. Do not bump it. 0.2.2 is closed, so these are test builds after it.
- **Git:** commit only to the session's own branch. No PR and no push to `main`. No keys or build outputs in git.
- **Before the next `sync-git`,** the new folders must also be copied into `Desktop\`, or the sync deletes them from
  `Git\`. The same happened with the Linux files; say this in each final report.

**Behaviour to include:** hit areas that cover the gaps between keys; apply a suggestion only if the text at the cursor
is still what it was; end the current word when the cursor moves; keep keys clear of the gesture bar; ask for no
permissions.

## Android

| New file | What |
| --- | --- |
| `Source/crates/likhon-jni/` | Small Rust crate that exposes `likhon-ffi`'s `Session` to Kotlin; add it to `Source/Cargo.toml` |
| `Android/app/` | Kotlin app: the keyboard service, the keyboard view, a setup and settings screen |
| `Android/build-android.sh` | Rust for each processor type, then Gradle, output in `Product/Android/` |
| `Android/README.md` | Build steps, what is tested, what is not |
| `.github/workflows/build-android.yml` | Tests and the APK artifact |

- Start the workflow on pushes to the branch too: a manual start needs the file on `main` first.
- Android 8 (API 26) and later; `arm64-v8a`, `armeabi-v7a`, and `x86_64` for the emulator; 16 KB memory pages.
- Id `app.likhon.keyboard`, following the Mac's `app.likhon.*`; test builds use `app.likhon.keyboard.test`. The id can
  never change after a public release, so the owner confirms it before then.
- The manifest asks for no permissions. Backups are off, so learned words stay on the phone.
- SQLite cannot open a file inside an APK: copy the dictionary to private storage on first run and again when it
  changes. Do this off the main thread; typing works without suggestions until it is ready.
- **Signing:** until the owner adds a key as a GitHub secret, each run signs with a temporary debug key, so testers
  must uninstall before updating. The session writes the steps to make a lasting key; the owner makes and holds it.

**Order**
1. `likhon-jni` with tests; `ami` + space gives `আমি ` from Kotlin.
2. Keyboard service, English and Phonetic, underlined word, backspace, Enter.
3. Suggestions, dictionary, learned words, password fields.
4. Probhat, Jatiya, symbols, digits, long-press, space-bar slide, tablet sizes.
5. Setup and settings screens, agreement, notices, icon.
6. CI with emulator tests, and the APK.

## iPhone and iPad

| New file | What |
| --- | --- |
| `iOS/Likhon/` | Setup app in Swift: how to turn the keyboard on, settings, agreement, credits |
| `iOS/LikhonKeyboard/` | The keyboard extension |
| `iOS/build-ios.sh` | Rust for device and simulator, then Xcode, output in `Product/iOS/` |
| `iOS/README.md` | Build, testing, sideloading, and the signing and App Store steps |
| `.github/workflows/build-ios.yml` | Simulator tests and the unsigned IPA artifact |

- iOS and iPadOS 16 and later, one app and one `.ipa` for both.
- **iPad:** its own wider layout with a number row, plus the small floating keyboard and Split View, where the
  keyboard must follow the width it is given and not the device type. A keyboard extension gets no keys from an attached
  physical keyboard; Apple does not allow it, so the README and setup app say so.
- Reuse the approach of `Mac/build-mac.sh` and `Mac/Likhon-Bridging-Header.h`.
- **No "Allow Full Access".** The extension then cannot rely on sharing data with the app, so settings and learned
  words live in the extension and its settings open from the keyboard itself.
- Keyboard extensions have a tight memory limit that Apple does not publish. The dictionary goes only in the
  extension and is read from disk. Measure memory early; the target is under 40 MB.
- iOS shows its own keyboard in password fields. That is expected.
- Always include a next-keyboard key when iOS asks for one; Apple requires it.
- The word being typed uses marked text; if an app handles that badly, insert and replace the word instead.
- The build only runs on GitHub's Mac runners. Start the workflow on pushes to the branch, because a manual start
  needs the file on `main` first. The existing Mac job uses `macos-15-intel`, so start there.

**What the unsigned IPA can do:** it cannot be installed as it is. A tester must re-sign it with their own Apple ID using a
sideloading tool; with a free Apple ID that lasts about 7 days. It is not something for the website.

**Written down for later, not done:** join the Apple Developer Program (99 USD a year), register the ids, sign,
TestFlight, privacy labels, App Store review. Check that the licences of everything shipped fit the App Store terms.

**Order**
1. Rust for iOS and an empty extension that builds in CI.
2. English and Phonetic with the underlined word; measure memory.
3. Suggestions, dictionary, learned words.
4. Probhat, Jatiya, symbols, digits, long-press, space-bar slide.
5. iPad layout, floating keyboard, Split View.
6. Setup app, settings, agreement, notices, icon.
7. Simulator tests on iPhone and iPad, unsigned IPA, signing and store guide.

## Later: better suggestions, on every system

Not part of the two builds, because it changes the shared engine and the dictionary on Windows, Mac and Linux too.

- Record how common each word is, and offer common words first. The change goes in `Dictionary::starting_with`
  (`Source/crates/likhon-store/src/lib.rs`) and `candidates` (`Source/crates/likhon-store/src/rank.rs`).
- One possible source is FrequencyWords 2018 (counts from film subtitles, about 45,000 usable Bangla words). It is
  CC BY-SA 4.0, so it must stay a separate, credited file and cannot become MPL-2.0. The owner decides on that first.
- English suggestions could come from SCOWL, a free English word list.
- New words are added only from a source with a known licence, through `Source/scripts/dict/build-dictionary.py`, and
  after a person has reviewed a sample.

## Verification

**Both**
- `cargo test -p likhon-engine -p likhon-store -p likhon-ffi` still passes, and
  `node Source/scripts/check-unijoy-excluded.mjs` passes on the source and on the unpacked package.
- UI tests type through the real keyboard: `ami ` gives `আমি `; `bangladesh ` gives `বাংলাদেশ `; tapping a
  suggestion types it once; backspace in the middle of a word; moving the cursor mid-word neither loses nor doubles
  it; a private field shows no suggestions and learns nothing.
- Screenshots in light and dark, on a phone and a tablet, upright and sideways, are sent to the owner.

**Android:** emulator tests in GitHub Actions on API 26 and the newest image (the cloud session has no emulator
support). Check the built APK: no permissions, a valid signature, 16 KB alignment, and its size (expected 10-20 MB).

**iPhone and iPad:** simulator tests on both in GitHub Actions, including the iPad floating keyboard; check that the IPA holds the app, the extension, the dictionary and notices.

**Needs people:** typing on real phones. Android: at least one Samsung or Xiaomi, with Messenger, WhatsApp and Chrome.
iPhone and iPad: one re-signed install each. Until then, both READMEs say "not tested on a real device".

## Not in this plan

A website download, Google Play, the App Store, and a version bump.
