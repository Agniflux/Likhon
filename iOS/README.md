# Likhon for iPhone and iPad

A setup app and a keyboard extension in Swift, around the same Rust typing engine as every other Likhon
(`Source/crates/likhon-ffi`). One `.ipa` serves both devices, from iOS and iPadOS 16.

**Status: test builds only. One real iPhone so far, and only a first look.** It has been tested in Apple's simulators (see
[Tested and not tested](#tested-and-not-tested)). The `.ipa` is unsigned: it cannot be installed as it is.

| File | What |
| --- | --- |
| `Likhon/` | The setup app: agreement, how to switch the keyboard on, a place to try it, credits |
| `LikhonKeyboard/Core/` | Typing logic without UIKit: the engine, the key layouts, keeping the field and the engine equal |
| `LikhonKeyboard/Views/` | The keys, the suggestion strip, the settings panel |
| `Shared/` | Colours and icons (made by `Tools/make-design.mjs` from `Reference/`), and `text.json` in both languages |
| `CoreTests/`, `run-core-tests.sh` | Tests of `Core/` against the real engine and dictionary; run on Linux too |
| `LikhonUITests/` | Tests that type through the real keyboard in a simulator |
| `Config/`, `Likhon.xcodeproj` | Bundle settings and the Xcode project |
| `build-ios.sh` | The build |

## Build

On a Mac with Xcode 26 or later, Rust (rustup) and Node:

```
./iOS/build-ios.sh              # the engine, then Product/iOS/Likhon-<version>-iOS-unsigned.ipa
./iOS/build-ios.sh test iphone  # or: test ipad
./iOS/run-core-tests.sh
```

Run `./iOS/build-ios.sh engine` once before opening `Likhon.xcodeproj`: the project uses files it writes to `iOS/build/`.
Without a Mac, push to `claude/ios-keyboard`: `.github/workflows/build-ios.yml` does all of it, and the `.ipa` and the
screenshots are on the run's page under Artifacts.

## How it works, and what iOS does not allow

- **No "Allow Full Access", no network, no permissions.** The setup app and the keyboard therefore cannot share data:
  the typing settings and learned words live in the keyboard, and its settings open from the gear beside the space bar.
  For the same reason the keyboard cannot tell whether the agreement was accepted in the app.
- **Password fields** always show Apple's keyboard. Likhon also treats one-time codes, card numbers, user names and any
  field with correction switched off as private: no suggestions, nothing learned.
- **An attached physical keyboard** does not reach Likhon. Apple gives keyboard extensions no keys from it.
- **The word being typed** is ordinary text, and is replaced as it changes. "Underline the word being typed" in the
  keyboard's settings marks it instead. It is off by default: while text is marked, iOS does not tell a keyboard that the
  person tapped elsewhere, so the next letters would still go into the old word.
- **Switching.** A tap on the অ/A key changes between Bangla and English. Holding it offers Phonetic, Probhat, Jatiya and English, and the
  next keyboard ("…") on devices where iOS shows no globe of its own: an iPad, an iPhone with a home button. The gear
  has the Bangla layouts too.
- **The look** is the same as on Android: rows, sizes and colours are in `.github/plans/phones-look.md`, and
  `CoreTests/LayoutTests.swift` checks the rows. Number, phone and date fields get a number pad, with the gear
  and the অ/A key only where iOS shows no globe of its own.
- **The layout follows the width it is given**, not the device: an iPad gets a number row, its small floating keyboard gets
  the phone layout.
- Suggestions and autocorrect work in Phonetic, as in the engine on every system. Probhat, Jatiya and English have none.

## Try it on a real device (sideloading)

A tester signs the `.ipa` with their own Apple ID, using a sideloading tool on a computer. In Sideloadly the signing mode must
be "Apple ID Sideload", and "Remove App Extensions" must stay off, or the keyboard is missing. An Apple ID with security
keys cannot sign there; use one with a trusted phone number. With a free Apple ID it
runs for about 7 days and then has to be signed again. The tool gives the app and the keyboard new ids; both must be
signed. After installing: Settings, General, VPN & Device Management, trust your own Apple ID; then follow the steps in the
app. With a Mac, opening `Likhon.xcodeproj`, choosing your team on both targets and pressing Run does the same.

This is for testers. It is not something to offer on the website.

## Signing, TestFlight and the App Store (for later)

None of this has been done. **The owner** does the steps marked with a star: they need the owner's identity, money or
decision. Never put a certificate, key or profile in git.

1. ★ **Join the Apple Developer Program** (99 USD a year, <https://developer.apple.com/programs/>). As an organization,
   Apple asks for a D-U-N-S number for Agniflux Enterprise, and shows that name as the seller.
2. ★ **Confirm the ids.** They are `app.likhon.keyboard` (app) and `app.likhon.keyboard.extension` (keyboard), set by
   `LIKHON_APP_ID` in `Config/Base.xcconfig` and `app_id` in `build-ios.sh`. They can never change after a release.
3. ★ **Register both ids** at Certificates, Identifiers & Profiles. No capabilities are needed: no App Groups, no push.
4. **Sign.** The simplest way is a Mac: run `./iOS/build-ios.sh engine`, open the project, choose the team on the targets
   Likhon and LikhonKeyboard, and let Xcode manage signing.
5. ★ **Create the app** in App Store Connect with the same id.
6. **Upload.** `CURRENT_PROJECT_VERSION` (from `LIKHON_BUILD_NUMBER`) must be higher for every upload of the same version. In Xcode: Product, Archive, Distribute App.
   Since 28 April 2026 Apple takes only builds made with Xcode 26 or later.
7. **TestFlight.** Up to 100 people of your own team can test at once; outside testers need a short beta review first.
8. **Privacy.** App Store Connect asks what is collected. Today's answer is "Data Not Collected": nothing leaves the
   device. A privacy policy address is required, and the policy must cover this app.
9. **Review.** Apple's rules for keyboards (guideline 4.4.1) ask that the keyboard works without full access and without a
   network, has a way to the next keyboard, and collects nothing beyond what typing needs. Tell the reviewer
   how to switch the keyboard on and that `ami` + Space gives `আমি `.
10. ★ **Before the first submission, settle the points below.**

### Licences against the App Store terms

This is a list to check, not legal advice.

| Part | Licence | Point to check |
| --- | --- | --- |
| Likhon, the layouts, the dictionary | MPL-2.0 | Section 3.2 wants recipients told where the source is (`SOURCE-OFFER.txt`, in the app), and the licence terms must not limit their right to it |
| Hind Siliguri | OFL-1.1 | May be bundled; its licence ships in the app |
| Rust libraries | MIT, Unicode-3.0, Zlib | Notices ship in the app |
| The larger word list | MPL-2.0 | `Source/assets/dict/mpl/SOURCE.md` says the sources of 676,678 added words are still being recorded. Finish that first |
| The agreement | Likhon's own | It does not name iPhone or iPad yet, and speaks of the Settings and files of other systems |

## Tested and not tested

**One real device so far:** on 2026-12-24 the owner installed it on an iPhone 15 Pro (iOS 27.4 beta) with Sideloadly and
reported that it works and that typing works in other apps (which ones is not recorded). Everything else below ran in
Apple's simulators or on Linux.

Tested by `run-core-tests.sh` (Linux): every key of every layout, and the typing rules against the real engine and
dictionary, on a stand-in for a text field.

Tested by `LikhonUITests` in simulators of iPhone 16 (iOS 26.2 and 18.6) and iPad Pro 11-inch (iPadOS 26.2):

- typing, backspace, suggestions, Return and dari in a text view, a text field and a web page;
- tapping elsewhere in the middle of a word, and moving the cursor by sliding on the space bar;
- no suggestions and no learning in one-time-code fields and in fields without correction; learning in ordinary ones;
- the three Bangla layouts, English, both kinds of digits, long presses, and the menu on a held অ/A key;
- every key inside the screen, upright, sideways and upright again; pictures in light and dark;
- the agreement, the home page and the credits of the setup app;
- number fields; going from field to field, eighteen times (a crash there was found and fixed this way);
- memory: about 33 MB with the dictionary open. The test's limit is 40 MB. Apple does not publish its own.

Tested on the finished `.ipa` (`check_ipa` in `build-ios.sh`): contents, version, both devices, unsigned, no full access,
no permissions, no network calls in the keyboard, no UniJoy.

Not tested:

- on real devices: any iPad, any other iPhone, and in detail: speed, heat, memory limits, long use;
- iOS 16, 17 and versions other than those above; iPhones with a home button, small and very large screens;
- a device with a home button: its number pad is the one tested on the iPad;
- the small floating keyboard and Split View on an iPad: the simulator could not be made to float the keyboard;
- other apps one by one, such as messengers, browsers and office apps, beyond the owner's first try;
- typing with "Underline the word being typed" switched on, since it stopped being the default;
- VoiceOver used by a person, and larger text sizes;
- TestFlight, App Store upload and review.
