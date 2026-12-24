# Likhon on phones and tablets: one look

**Owner's decision, 2026-12-24:** the keyboard looks the same on Android, iPhone and iPad. This page replaces every earlier
instruction to either build about style, rows, the gear or the globe.

**The reference is the iPhone and iPad build** at commit `d1f209a` on `claude/ios-keyboard`, with the changes marked **new**
below. Android changes to match it. Sizes are in points on Apple systems and dp on Android: the same number in both.
Neither build changes the look on its own. If something here cannot be done, stop and ask the owner.

## Owner's decisions

- All keys are the same flat rounded rectangle. No pill shapes.
- **Gear:** in the bottom row, just right of the space bar and left of the dari or full stop key (left of the hide key on
  tablets), on every page except the number pad. Never in the top bar. (Owner, 2026-12-24, later the same day: this
  replaces "first key at the left".)
- **No globe key.** The systems have their own.
- **Likhon's own অ/A icon** (`languages` in `Reference/design-v2/icons.js`, in its two colours) stands for both switching
  language and choosing a layout: on the language key, and **new** beside the layout choice in Settings and in the setup
  app's tip about switching. No text such as "EN" and no other icon in its place.
- **Probhat and Jatiya on phones have five rows,** with the number row on top.
- A sign that sits on a letter stands alone, without the dotted circle.

## Rows on a phone

| Row | Phonetic and English | Probhat | Jatiya |
| --- | --- | --- | --- |
| Digits | none | ১ ২ ৩ ৪ ৫ ৬ ৭ ৮ ৯ ০ | ১ ২ ৩ ৪ ৫ ৬ ৭ ৮ ৯ ০ |
| 1 | q w e r t y u i o p | দ ূ ী র ট এ ু ি ও প | ঙ য ড প ট চ জ হ গ ড় |
| 2 | a s d f g h j k l | া স ড ত গ হ জ ক ল ে ো | ৃ ু ি ব ্ া ক ত দ |
| 3 | Shift z x c v b n m Backspace | Shift য় শ চ আ ব ন ম ্ Backspace | Shift ঁ ো ে র ন স ম Backspace |

**Bottom row, every page:** `?123` 1.25, comma 1, অ/A 1, space (the rest), gear 1, full stop or dari 1, Return 1.5, where a
letter is 1 and the row is 10. On the symbol pages `?123` reads `কখগ`, or `ABC` in English.

**Symbols, first page:** `1 2 3 4 5 6 7 8 9 0` / `@ # ৳ % & - + ( ) /` / `=\<` `* " ' : ; ! ?` Backspace

**Symbols, second page:** the digits / ``~ ` | • √ π ÷ × ° =`` / `?123` `। ॥ { } [ ] \` Backspace

**Corner signs and long presses:** as in `iOS/LikhonKeyboard/Core/Layouts.swift` at the reference commit. In Phonetic and
English the top row holds digits, and `a` to `m` hold ``@ # $ % & - + ( ) * " ' : ; ! ?`` (৳ for $ in Bangla).

**Number, phone and date fields (new on iPhone and iPad):** the number pad Android already has, with the same keys.

**Tablets:** the wide rows in `Layouts.swift` (`wideLatin`, `wideFixed`, and `bottom` with `wide`).

## Sizes

| | Phone | Phone narrower than 350 | Phone sideways | Tablet, 600 and wider | Tablet, 1000 and wider |
| --- | --- | --- | --- | --- | --- |
| Row height, gap included | 54 | 47 | 39 | 58 | 68 |
| Top bar | 44 | 44 | 34 | 48 | 50 |
| Gap across / down | 5 / 7 | 5 / 7 | 5 / 5 | 7 / 7 | 8 / 8 |
| Letter | 24 | 24 | 21 | 24 | 26 |
| Corner radius | 7 | 7 | 6 | 8 | 8 |

Room at the sides is 3 (6 on tablets) and 6 in total below the keys. Android may lower the rows when the keyboard would
cover more than half of the screen.

## Colours

Names are from `Reference/design-tokens.json`.

| Part | Light | Dark |
| --- | --- | --- |
| Behind the keys | `surface2` | `bg` |
| Letters, digits, signs, space | `surface` | `line` |
| Gear, `?123`, অ/A, Shift, Backspace, hide | `line` | `surface2` |
| Return | `accent`, sign in `on` | the same names |
| Pressed key | `sel` (Return: 70% opacity) | the same |
| Enlarged letter, long-press choices | `surface` | `line` |
| The choice in use | `accent`, text in `on` | the same names |
| Letters | `ink` | `ink` |
| Corner signs, layout name on the space bar | `muted` | `muted` |

Each key has a 1-point edge below it: black at 12%.

## Signs on the keys

- Icons from Likhon's set, at most 24 wide: `settings`, `languages`, `arrow-up` (Shift), `chevrons-up` (Shift locked),
  `corner-down-left` (Return), `chevron-down` (hide). Shift keeps its key colour when it is on.
- When a field asks for search, send, next or done, Return still shows `corner-down-left`; screen readers say the action.
- **Backspace (new on both):** Likhon's set has no such icon, one system's symbol may not be used on the other, and the
  character ⌫ looks different on each. Both draw this outline on a 24 grid, in `ink`, line 1.8, round ends and joins, no fill:
  `M9 5.5H19.5a1.5 1.5 0 0 1 1.5 1.5v10a1.5 1.5 0 0 1-1.5 1.5H9L3 12z M11.5 9.5l5 5 M16.5 9.5l-5 5`
- The space bar shows the layout in use: ফোনেটিক, প্রভাত, জাতীয় or English.
- The language key has a small "…" in its corner. A tap switches Bangla and English. A hold offers ফোনেটিক, প্রভাত, জাতীয়,
  English, and last "…" for other keyboards (**new** on iPhone and iPad: "…" and not a globe; only where the system shows
  no key of its own).

## Top bar

- **While typing:** three suggestions (five on tablets), the rest by sliding. The one Space types stands second, in `accent`
  on a rounded ground of the letter keys' colour, radius 8. Thin lines between words. Hind Siliguri 18.
- **Otherwise:** "Likhon" in the middle, 14, `muted`, and on phones the hide button at the right.

## Settings and the setup app

The same order, words, colours and icons in both: Layout (with the অ/A icon), digits, dari or full stop, suggestions,
autocorrect, learning, forget learned words. A setting that only one system has comes after these.

## What stays different, because the system decides it

- On iPhone and iPad, Settings opens inside the keyboard; on Android it opens the app.
- The system's own bar and buttons below the keyboard, and its rounded top on newer iPhones.
- Vibration: Android only. An iPhone keyboard needs Full Access for it, which Likhon does not ask for.
- The underline below the word being typed: always on Android; off by default on iPhone and iPad, where it causes errors.

## Checks

- Both builds test the rows above against this page, for every layout and page.
- Each sends the owner the same pictures, light and dark: Phonetic, Probhat and both symbol pages on a phone; Phonetic on a
  tablet; and Phonetic with suggestions showing.
