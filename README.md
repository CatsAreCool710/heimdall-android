# Heimdall for Android

The Android app for Heimdall, a privacy-first push-to-talk app: channels
and contacts, live voice with talk tones, end-to-end encrypted, on a server
you can host yourself that cannot hear what is said. Made to be used all
day with TalkBack, with the screen off and the phone in a pocket, and to be
as clear for sighted people.

## Very experimental

Heimdall is very experimental, and this app most of all: it does not log
in yet. Heimdall has not been released, its encryption and login code have
not had an independent security audit, and its protocol, database and
saved files still change in ways that break what came before. Don't rely
on it yet to keep anything private or to reach anyone when it matters.
It's written with AI help; see [How Heimdall is made](#how-heimdall-is-made).

What there is so far:
- the engine built for Android and called from Kotlin;
- logging in, with a password or a login link, staying logged in, and
  linking the phone to the account;
- the Channels and Contacts lists, with how many are online, pins (on
  every device or this phone only) and a choice of order;
- talking and hearing, with the app open: hold the talk button, or
  double tap it to keep talking; the sound goes through AAudio for the
  least delay, on the loudspeaker or the earpiece;
- secrets kept with a key in the Android Keystore;
- a screen of checks: the encrypted storage, certificates, and voice
  playing after a restart.

Conversations, with their history and messages, come next.

## Layout

- `app/`: the app, in Kotlin with Jetpack Compose and Material 3, for
  Android 12 and later.
  - `ui/kit/` and `ui/theme/`: the accessibility and interface kit, copied
    from Heidrun (another accessible Android app): every control is built
    from it, so each behaves the same with every screen reader, and a test
    fails on one built outside it.
- `heimdall-client/`: the heimdall-client repository, a git submodule. Its
  `heimdall-mobile` crate is the engine every Heimdall app shares,
  wrapped for Kotlin with UniFFI; the build compiles it with cargo-ndk.

## Building

Clone with `git clone --recursive`, then see
[CONTRIBUTING.md](CONTRIBUTING.md#setting-up) for the tools. Then:

```
./gradlew :app:assembleDebug
```

## Installing

There are no releases yet. Signed APKs will come on this repository's
releases page, not in an app store at first: stable releases from `main`, and
a dev build for every push to `dev`, marked pre-release. Both are the same
app, signed with the same key, so you can move between them without
uninstalling.

**Keeping up to date with [Obtainium](https://github.com/ImranR98/Obtainium):**
add this repository's address in Obtainium. For dev builds, turn on
**Include prereleases** in Heimdall's settings in Obtainium.

How releases are made is in [dev-docs/releasing.md](dev-docs/releasing.md).

## How Heimdall is made

Much of Heimdall's code and documentation is written with AI coding tools,
mainly Claude, directed by its maintainer, a programmer who uses a screen
reader every day. The maintainer reviews the AI's changes before they go in,
and changes are built and tested before they're committed. Security-sensitive
parts are built on established libraries (OpenMLS, SFrame, OPAQUE, SQLCipher,
Tink and others) rather than written from scratch, and AI reviews of the
design and code are run along the way, but none of that replaces an
independent audit.

AI can get things wrong in ways that aren't obvious, including in security
code. If something looks wrong, reads oddly or doesn't work with your screen
reader, please report it.

If software made with AI isn't for you, that's completely fine, and no hard
feelings.

## License

Heimdall for Android is free software under the GNU Affero General Public
License, version 3 only ([LICENSE](LICENSE)). You may use, change and
share it. If you share a changed version, or let people use a changed one
over a network, you must offer them its source code under the same
license.

The accessibility kit and some other files are copied from Heidrun, under
the GNU General Public License, version 3 or later, which may be combined
with the AGPL; each keeps its copyright lines and says it was copied. The
engine it links, heimdall-core and the protocol crates, is under the
Apache License, version 2.0. The fonts are under the SIL Open Font
License 1.1: see `app/src/main/assets/licenses`.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): setting up, the `dev` and `main`
branches, commit messages, and the checks that run before each push.
