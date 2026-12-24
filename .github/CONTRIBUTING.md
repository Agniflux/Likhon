# Contributing to Likhon

Thank you for helping. Bug reports, wrong or missing words, Bangla text reviews and code are all welcome. Everyone here
follows the [code of conduct](CODE_OF_CONDUCT.md).

## Report a problem or suggest something

[Open an issue](https://github.com/Agniflux/Likhon/issues/new/choose) and pick the form that fits. Search the open issues
first. Never put private text, passwords or personal details in an issue: everyone can read it.

Something hard to use with a screen reader, the keyboard alone or large text? See the [accessibility page](ACCESSIBILITY.md).

A security problem does not go in an issue. See the [security policy](SECURITY.md).

## Send a change

1. For anything bigger than a small fix, open an issue first, so that we can agree on it before you spend time.
2. Fork the repository and make a branch from `main`.
3. Build it. The steps for Windows, Linux and Mac are in the [README](../README.md).
   Android, iOS and iPadOS are in development; the [plan](plans/phones.md) says how they are built.
4. Run the tests:

   ```sh
   cd Source
   cargo test -p likhon-engine -p likhon-store -p likhon-ffi
   cd ..
   node Source/scripts/check-unijoy-excluded.mjs
   ```

5. Open a pull request. Say what changed, why, and on which systems you tried it. One subject for each pull request.

## Rules for changes

- **Typing rules live in the engine.** They go in `Source/crates/likhon-engine`, with a test. The Windows, Mac and Linux
  parts only pass keys in and show what comes back.
- **Privacy comes first.** Never store, log or send what a person types. No new network access without agreeing on it in an
  issue first.
- **Text on the screen** goes through the text library in `Source/shared/text/`, English first. New Bangla is marked for
  review until a native speaker has checked it.
- **Words for the dictionary** need a source with a license that lets us use them.
- **Only code and data you may share.** Name the source and license of anything you did not write. We cannot take code
  under the GPL, or the UniJoy layout.
- **Never commit** build outputs, keys, passwords or `.env` files.

## License

Likhon's code is under the [Mozilla Public License 2.0](../LICENSE). By sending a change you agree that it is shared under
the same license, and that you have the right to share it. You keep the copyright of your work.
