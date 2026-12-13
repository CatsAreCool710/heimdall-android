# Changelog

What changed in each release of Heimdall for Android. Each version starts with Breaking changes, what stops working with older apps or servers, and Upgrading, what to do when moving to it, when it has any. Its changes are then grouped as Added, Changed, Removed, Fixed and Security, in the style of [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), one line each; the [user guide](docs/index.md) has the details. Dev builds also list their own commits.

## [0.1.0] Unreleased

### Breaking changes

- The app needs a Heimdall server of the same release. Before version 1.0, the protocol changes between releases while its version on the wire stays 1, so an older server may refuse to connect, or work only in part.

### Upgrading

- Update the server first, then the app.
- Each release, and each dev build, installs over the app you have, signed with the same key, so you can move between dev builds and stable releases without uninstalling. Settings and sound packs are kept. Before version 1.0, an update may still mean logging in again, linking the phone again, or losing the history kept on it.

### Added

- Push-to-talk in channels and with contacts, end-to-end encrypted: hold the talk button, or double tap it to keep talking, with talk tones that say when the channel is yours.
- Press to start and stop, in Settings > Push to talk, for the talk button and for a headset's button.
- Voice activity, off by default: talking starts when the microphone hears you and stops when you go quiet, with a choice of sensitivity and how long a silence ends it.
- Logging in with a password, a login link or its QR code, or through your server's web page with Log in with your browser, where passkeys, password managers and two-step verification work. Stay logged in is on by default.
- Linking a new phone to your account with a code from a device that's already logged in, and giving another device a one-time login link from Settings > Account > Devices.
- Creating an account, with an invite code or link, or its QR code.
- The Channels and Contacts lists, with who's online, unread messages and missed voice, pins on every device or this phone only, and a choice of order.
- Conversations with their history of text and voice messages, replies, reactions, Play missed voice messages, and a message field.
- Each conversation's options: Nudge, Who can hear, Hear only this conversation, Mute voice, Mute notifications, its own volume, Read messages aloud, Verify, Share link, Invite someone, Report, Delete history, and leaving a channel or removing a contact.
- New channels, joining channels by name or link, adding contacts, and Invites and requests, with Auto-join channels from contacts off by default.
- Status: Available, Away, Busy or Invisible, with a status message, and Away when idle, off by default.
- Settings > Input: the microphone, Keep Bluetooth audio at high quality, microphone volume, noise suppression, echo cancellation, automatic gain, and voice quality.
- Settings > Output: the output device, output volume, Deafen, speaker or earpiece, what other conversations do while you talk, full or half duplex, faster playback of missed voice messages, and hearing yourself from other devices.
- Sounds and vibration: a sound style, sound packs from a zip, each sound changeable to an Android sound or an audio file, and a vibration pattern for each sound.
- Voice in Do Not Disturb: as a call, the default, as an alarm, as accessibility audio, or following Do Not Disturb.
- Reading messages aloud as they arrive, on by default, from every conversation or only the open one, through your screen reader or text-to-speech.
- A high contrast dark and light theme, an easier-to-read font, Do not dim text, a thicker focus outline, larger touch targets, keeping the screen on, and screen and camera flashes for messages, all off by default.
- Staying connected in the background, starting when the phone restarts, on by default, and Push wake-up through a push app of your choice, off by default; the phone's built-in push service is never used.
- Report someone, from a contact's options or their message, to the server's moderators.
- Managing a channel for its moderators, admins and owners: kick, ban, its settings, its staff, invite-only or public, and Delete channel.
- Server staff screens for the server's moderators, admins and owners: reports, channels, sign-ups, accounts and their roles, bot requests, announcements and the message of the day, blocked channel names, server settings and restarts.
- A user guide, in docs/.
- About Heimdall, in More options and on the login screen: the version, what "very experimental" means, the copyright and license, the user guide, reporting a problem and the source; and Licenses, with the full text of each license the app includes.

### Changed

- Heimdall for Android is now under the GNU General Public License, version 3 or any later version, in place of the GNU Affero General Public License, version 3 only. It comes with no warranty. The engine it links, heimdall-core, is under the same license, and the protocol crates under MIT or Apache 2.0.
- New channels are invite-only by default: Invite-only starts on in Create channel.
- The main screen has bottom tabs: Contacts, Channels and Requests, each with a count of what's new read with its name, and each keeping its place in its list.
- More options changes with the tab. Every tab has Create channel, Find a channel, Add contact, Settings and Help; Channels and Requests add Join with a link; Contacts and Channels add Sort conversations. Server staff also get Reports and Server settings, opening straight to those pages.
- Moved: channel invitations, contact requests and Auto-join channels from contacts, from the Invites and requests dialog to the Requests tab; how many are online, from under each tab's name to the first line of Contacts and Channels.
- Renamed: New channel is now Create channel, and Join channel is now Find a channel.
