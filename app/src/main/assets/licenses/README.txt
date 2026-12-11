Licences of the work Heimdall for Android includes. Heimdall itself is under the
GNU Affero General Public License 3.0 only (LICENSE at the top of the source).

- GPL-3.0.txt: the accessible kit, theme and helpers copied from Heidrun (and HexDroid,
  which Heidrun is based on). Section 13 of both licences lets them be combined with
  Heimdall's AGPL code; each copied file keeps its copyright lines. Among them, the vibration
  player (AppHaptics.kt), whose patterns Heimdall's HapticPatterns.kt plays from each
  sound's pulses, made with the sound as Heidrun's sound tools do, the sound themes (SoundThemes.kt) and the
  Sounds settings page (SoundsPage.kt), and text-to-speech and the camera light for
  accessibility (access/TtsSpeaker.kt, access/CameraFlash.kt).
- Apache-2.0.txt: heimdall-core and the Heimdall protocol crates, AndroidX, Jetpack Compose,
  Material 3, Media3 (the headset button), Kotlin and kotlinx, Tink, DataStore, UniFFI, the
  UnifiedPush connector (waking by push) with Guava, ZXing and ZXing Android Embedded
  (making and scanning QR codes), and rustls-platform-verifier (also under
  MIT)
- Unicode-3.0.txt: the emoji picker's emoji, names and keywords, from Unicode's emoji list and
  CLDR, by Unicode, Inc. tools/emoji/make_emoji_data.py (from Heidrun) makes assets/emoji
  from them

Fonts, each under the SIL Open Font License 1.1, unmodified, as published at
https://github.com/google/fonts (ofl/):

- Atkinson Hyperlegible, by the Braille Institute of America: OFL-atkinson-hyperlegible.txt
- Inter, by The Inter Project Authors: OFL-inter.txt
- Open Sans, by The Open Sans Project Authors: OFL-open-sans.txt
- JetBrains Mono, by The JetBrains Mono Project Authors: OFL-jetbrains-mono.txt
