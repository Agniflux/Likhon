# Accessibility

We want everyone who types Bangla to be able to use Likhon. This page says plainly what helps today and what does not work
yet. Likhon has not been audited against an accessibility standard, and has not been tested by people who use screen
readers every day.

## What helps today

- **Text size:** Settings > Appearance on Windows.
- **Light, dark and high contrast:** every Windows theme has a light and a dark version, and a high contrast theme is in the
  Likhon library. The standard colours for text have a contrast of at least 4.5 to 1 with the page behind them.
- **The keyboard:** suggestions can be chosen with the keyboard, and the Settings window shows which control is selected.
- **The mouse:** on Windows, the on-screen keyboard (Ctrl + Alt + K) types into the app you are using.
- **Screen reader names:** controls in the Windows Settings window have names for screen readers.

## What does not work yet

- **On Windows, screen readers are not told about** Likhon's own top bar, suggestion window or on-screen keyboard. The text
  you type goes into your app as usual.
- **Not tested:** Narrator and NVDA on Windows, VoiceOver on Mac, Orca on Linux, voice control and switch devices.
- **Android, iOS and iPadOS:** these versions are test builds. Their keys have names for screen readers, but nobody has tried
  them yet with TalkBack or VoiceOver in daily use.

If you use one of these, your experience would help us a lot.

## Tell us about a barrier

[Open an accessibility issue](https://github.com/Agniflux/Likhon/issues/new?template=2-accessibility.yml). You do not have to
say anything about your health or disability; what blocks you is enough. If the form itself is a barrier, or you would
rather not write in public, email **info@agniflux.com**. English and Bangla are both fine.

## If you send code

- Everything must work with the keyboard alone, and show where the focus is.
- Every button and field needs a name for screen readers, from the text library.
- Text needs a contrast of at least 4.5 to 1, in light and in dark. Never use colour as the only sign.
- Respect the text size the person has chosen.
