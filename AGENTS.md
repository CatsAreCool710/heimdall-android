# Notes for AI coding agents: Heimdall for Android

Read [README.md](README.md) and [CONTRIBUTING.md](CONTRIBUTING.md) first.

- The engine is Rust, in the `heimdall-client` submodule
  (`crates/heimdall-mobile` wraps `heimdall-core` with UniFFI). Change it
  there, in its own repository, and move the pin here.
- Commands and events cross as the control socket's JSON; audio crosses as
  Opus frames, coded by the engine's `VoiceEncoder` and `VoiceDecoder`.
- Build every screen from `ui/kit`; `AccessibilityKitTest` fails on
  controls built outside it. Heimdall is in English only; every string
  is used (`StringsTest`).
- Never log or copy conversation content, keys, passwords, tokens, login
  links or recovery words.
- Names in examples and tests: `example.org`, `heimdall.test` and other
  reserved names, and test people such as Kim, Sam and Ana. Never real
  domains or personal details. Do not name other push-to-talk products.
- Conventional Commits; never bypass the hooks (`--no-verify`). Commit on
  `dev`; do not push unless the maintainer asks.
- Do not install or launch the app on the maintainer's phone unless asked.
