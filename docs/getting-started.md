# Getting started

## Installing

Hermod for Android isn't in an app store. Signed APKs are on this
repository's releases page: stable releases, and a dev build for every
change, marked pre-release. Both are the same app, signed with the same
key, so you can move between them without uninstalling.

Hermod needs Android 12 or later.

**With [Obtainium](https://github.com/ImranR98/Obtainium)**, which keeps it
up to date: add this repository's address in Obtainium. For dev builds,
turn on **Include prereleases** in Hermod's settings in Obtainium.

**By hand:** download `heimdall-android-v<version>.apk` from a release and
open it. Each release lists the APK's SHA-256, to check your download
against.

## Permissions

Hermod asks for each permission when it first needs it:

- **Microphone**, to talk. Without it, the talk button says so.
- **Notifications**, for the ongoing notification that keeps Hermod
  connected and for messages and requests.
- **Camera**, only to scan a QR code, and only while the scanner is open.
- **Run in the background without battery limits**: see
  [Keeping Hermod running](#keeping-hermod-running).

## Logging in

The login screen has, from top to bottom:

- **Address**: your whole address, such as kim@example.org.
- **Password**.
- **Server**: leave it empty. Hermod finds the server from your
  address. Fill it in only if your server's Admin says to.
- **Stay logged in**: on to start with. Hermod then logs in by itself
  whenever it starts. Your password is never saved; the engine keeps a
  login for this phone instead, which you can log out from any of your
  devices.
- **Log in**.
- **Log in with your browser**: see below.
- **Log in with a link**: a login link from another device, pasted into
  **Login link**, or **Scan a login QR code**.
- **Create an account**: see below.
- **About Hermod**: the version, what "very experimental" means, and the
  licenses.

If logging in fails, the reason is shown above the fields, such as a wrong
password or a server that cannot be found.

### Logging in with your browser

This logs in on your server's own web page, where passkeys, password
managers and two-step verification all work. Type your address first, then
choose **Log in with your browser**.

Hermod gets a code from the server, opens the server's login page in
your browser, and shows **Your code**, such as BCDF-GHJK. Log in on the
page, check that it shows the same code, and approve it. Hermod then logs in by itself. The code works for
a few minutes; the screen says how many.

If the browser didn't open, or you closed it, choose **Open the login page
again**. If no browser can open it, the screen shows the page's address to
open on any other device. **Cancel** stops waiting.

When Stay logged in was off, Hermod asks once the code is approved
whether to stay logged in on this phone.

### Two-step verification

If your account uses an authenticator app, Hermod asks for its code after
your password. A backup code works too. With the browser login, the server's
page asks for it instead.

### Creating an account

**Create an account** asks for the address you want, a password, an invite
code or link if the server needs one (or **Scan a QR code** for the
invite's QR code), and a note for the server's Admins, for servers where
Admins approve new accounts. **Back to log in** returns to the login form.

Some names are reserved, in any letter case and in any spelling that
looks like them, such as `R00T`: admin, administrator, owner,
moderator, mod, support, staff, system, root, hermod, hermod and
server. The server says "The name Admin is reserved. Choose another
name." A name that looks too much like an account's on the server, such
as `Kirn` beside `Kim`, is refused with "That name looks too much like
the name of an account that already exists. Choose another name." It
does not say which account. A name cannot start with `-`. Hermod checks a
reserved name and a leading `-` before sending, and says "The name Admin
is reserved. Choose another name." or "A name cannot start with -. Choose
another name."

### Login links from elsewhere

Opening a `hermod://login` link from another app or a web page never
logs you in by itself. Hermod first asks **Log in with this link?** and
names the account and server. If you're already logged in, it says that
this ends that login. Only continue if you made the link yourself.

## Linking this phone to your account

Your messages are encrypted with your account's keys, which the server
never has. The first time you log in on a new phone, it doesn't have them
yet, and Hermod shows **Link this phone** with a code, as text and as a
QR code. On a device that's already logged in, choose to link a device and
type the code there, or scan the QR code. The keys then come to this phone,
encrypted, and the tabs appear.

Linking needs a device that already has the keys. If you have none, the
desktop app can restore them from the recovery key you wrote down when you
made the account, and can then link the phone. The desktop guide's
[keys and devices](https://github.com/CatsAreCool710/heimdall-client/blob/dev/docs/keys-and-devices.md) page has
the details.

## Keeping Hermod running

To hear people with the screen off, Hermod stays connected in the
background, with an ongoing notification that says **Connected** and what
the talk button talks to. That notification has **Talk to** or **Stop
talking**, **Reply**, and **Exit**.

Android stops apps in the background to save battery unless you let them
run. **Settings** > **Connection** says whether Android may stop Hermod,
and has **Let Hermod run in the background** until Android allows it.
Some phones also have their own list of sleeping apps; keep Hermod off
it.

With **Start when the phone restarts** on (in **Settings** >
**Connection**), Hermod reconnects with your saved login after a restart
or an update. Android may keep incoming voice silent until you open
Hermod once after a restart, so a notification asks you to.

On Android 17 and later, Android also mutes voice from Hermod started
after a restart unless Hermod has the **Nearby devices** permission, which
Bluetooth headsets and push-to-talk buttons use too. After your first
login, with **Start when the phone restarts** on, Hermod says why in a
dialog, **Bluetooth access**, with **Continue**, which lets Android ask,
and **Not now**. Turning **Start when the phone restarts** on asks again.
If you say no, Hermod says "Without Nearby devices, Bluetooth headsets and
push-to-talk buttons do not work, and voice may be muted after the phone
restarts. To allow it later: Settings, Connection, Allow Bluetooth
access."

**Push wake-up** lets the server wake Hermod when Android has closed its
connection anyway. It needs a separate push app installed; the phone's
built-in push service is never used. The push names no one, and the push
service learns only that a push was sent. It's in **Settings** >
**Connection**.

**Exit**, in **More options** or the notification, disconnects and closes
Hermod until you open it again. You stay logged in.
