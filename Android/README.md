# Likhon for Android

The Likhon keyboard for phones and tablets, Android 8 (API 26) and later. The typing engine is the same Rust code as on
Windows, Mac and Linux; the app around it is Kotlin.

**Status: test builds only. Not tested on a real device.** It has been typed on in emulators only. There is no public
release, no store page and no download on the website.

## What it does

- Phonetic, Probhat, Jatiya and a standard English QWERTY keyboard, with a key that switches Bangla and English (hold it for every layout and
  the phone's other keyboards).
- A suggestion strip, autocorrect and learned words, from the same dictionary and engine as the other systems.
- The same look as Likhon on iPhone and iPad: rows, sizes and colours are in `.github/plans/phones-look.md`, and
  `BoardsTest.kt` checks them. A digit or sign in the corner of every letter (hold the key for it), the gear for Settings
  first in the bottom row, five rows for Probhat and Jatiya on phones. No globe key: Android shows its own.
- Bangla or English digits, two symbol pages, Shift and Shift lock, repeating Backspace, more letters on a long press, and
  sliding on the space bar to move the cursor. Light and dark. Phones and tablets, upright and sideways.
- Password fields, private browsing and fields that ask for no suggestions: nothing is suggested and nothing learned.
- No permissions at all, so no internet access. Nothing typed is logged. Learned words stay in the app's private storage,
  out of every backup, and can be seen, saved to a file or deleted in Settings.

Not in this version: AI grammar, voice, swipe typing, clipboard history, one-handed mode, themes, sync, the online library.

## Files

| Path | What |
| --- | --- |
| `app/src/main/java/app/likhon/keyboard/Typing.kt` | Carries the engine's answers into the text box: the underlined word, the cursor, suggestions |
| `.../LikhonService.kt` | The keyboard service: which field, which keys, Shift, Enter |
| `.../Boards.kt` | Which keys each layout and page shows |
| `.../KeyboardView.kt`, `KeyOverlay.kt`, `InputView.kt` | Drawing, touches, the suggestion strip, screen-reader support |
| `.../Screens.kt` | Setup, settings, learned words, the agreement and the notices |
| `.../Engine.kt` | The engine for Kotlin (Rust side: `Source/crates/likhon-jni`) |
| `scripts/make-resources.mjs` | Makes colours, icons, font, layouts, dictionary and legal texts from the shared files at build time |
| `build-android.sh` | Engine, app and checks; output in `Product/Android/` |
| `scripts/check-apk.sh` | Permissions, signature, 16 KB alignment, contents, size |
| `scripts/emulator-tests.sh` | Starts an emulator and runs the typing tests on it |

## Build

Needs Rust (rustup), Node, Java 17 or later (built with 21), and the Android SDK with `platforms;android-37.0`,
`build-tools;37.0.0` and `ndk;28.2.13676358`. On Windows, run it in WSL.

```
export ANDROID_HOME=/path/to/android/sdk
Android/build-android.sh           # Product/Android/Likhon-<version>-android-test.apk
Android/build-android.sh --test    # the tests that need no phone
Android/build-android.sh --engine  # only the Rust part; then open Android/ in Android Studio
```

GitHub builds it too, on every push to `claude/android-keyboard`: Actions > Build Android > the newest run > Artifacts >
`likhon-android-test`. (A manual start needs the workflow file on `main` first.)

The version comes from `Source/Cargo.toml`. Test builds use the id `app.likhon.keyboard.test`, so one can sit beside a
later public Likhon. **The public id is `app.likhon.keyboard`. It can never change after a release: the owner confirms it
first.**

## Install a test build

1. Copy the APK to the phone and open it. Android asks to allow installing from that app; allow it once.
2. Open Likhon: read and accept the agreement, turn Likhon on, choose it, and try it in the box below.

Without a lasting key every build is signed with a different temporary key, so **uninstall the old test build before
installing a newer one**. That also deletes its learned words.

## A lasting key (the owner only)

With one key for all builds, updates install over each other. The key is made and kept by the owner, never by a build
session, and never put in git, chat or email. Whoever has it can publish as Likhon; if it is lost, updates stop working.

1. On your own computer:
   `keytool -genkeypair -v -keystore likhon-android.jks -alias likhon -keyalg RSA -keysize 4096 -validity 10000`
2. Keep the file and its password in two safe places (a password manager and an offline copy).
3. Turn the file into text: `base64 -w0 likhon-android.jks` (on a Mac `base64 -i likhon-android.jks`; in PowerShell
   `[Convert]::ToBase64String([IO.File]::ReadAllBytes("likhon-android.jks"))`).
4. In GitHub: Settings > Secrets and variables > Actions > New repository secret, four times:
   `LIKHON_ANDROID_KEYSTORE_BASE64` (the text from step 3), `LIKHON_ANDROID_KEYSTORE_PASSWORD`,
   `LIKHON_ANDROID_KEY_ALIAS` (`likhon`), and `LIKHON_ANDROID_KEY_PASSWORD` (the same password, unless you set another).
5. The next run signs with it. Uninstall the old test build one last time.

## Tests

| Where | What |
| --- | --- |
| `cargo test -p likhon-jni` | The Rust layer, with the shipped dictionary |
| `app/src/test` (no phone needed) | The real engine typing into a text box that answers late; every key of every layout; touches; drawings of the keyboard in `app/build/keyboard-pictures` |
| `app/src/androidTest` (emulators in GitHub Actions) | Injected touches on the real keyboard, typing into another app's text box, web pages, an app that restarts its text box after every letter, and Likhon's own box: Android 8 (API 26) and Android 16 (API 36) on a phone, and Android 16 with 16 KB pages on a tablet |

**Not tested: Android 17 (API 37), the newest.** Its emulator images crash by themselves on GitHub's machines, before Likhon
is installed: the system stops (`hasReadColorBufferDma`) whenever it reads a picture of the screen. Tried in December 2026
with images 37.0 and 37.2 and four emulator versions. The app is built for Android 17. When a fixed image comes out, add it
to the list in `.github/workflows/build-android.yml`.

**Not tested, needs people:** any real phone or tablet; Samsung, Xiaomi and other makers' Android; Messenger, WhatsApp,
Chrome and other real apps; TalkBack with a person using it; folding phones; the look of the keys to a Bangla typist.

## Known limits

- In Phonetic, a vowel typed right after a consonant that is already in the text gives the full vowel (the engine only
  knows the word being typed). In Probhat and Jatiya the vowel sign joins it.
- A word that continues letters already in the text gets no suggestions and is not learned: it is only part of a word.
- Phones show Probhat and Jatiya with the digit row; ঞ, ৎ and the rare currency signs are on held digits, as above the
  digits of a full keyboard. Tablets have every key in its place.
- The engine has no AltGr yet. The rare AltGr letters are on a long press, except the nukta (়) and Assamese ৰ and ৱ:
  a vowel sign after them would come out wrong.
- Suggestions show the shorter words first, because the dictionary does not record how common a word is.
- A keyboard attached to the phone types without Likhon.
- All Bangla text in the app needs a native speaker's review (`res/values-bn/strings.xml`).
- The software license agreement names Windows, macOS and Linux but not Android. That is for the owner to change.

## Before the next sync-git

`Android/`, `Source/crates/likhon-jni/`, `.github/workflows/build-android.yml` and the changes to `Source/Cargo.toml`,
`Source/Cargo.lock` and `NOTICES.md` must also be copied into `Desktop\`. Otherwise the sync removes them from `Git\`.
