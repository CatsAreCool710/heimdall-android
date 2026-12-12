# Using Heimdall

## The tabs

Once you're logged in, Heimdall opens on three tabs at the bottom of the
screen:

- **Contacts**: your contacts.
- **Channels**: the channels you're in.
- **Requests**: channel invitations and contact requests waiting for you.

A tab with something new says how much in its name, such as "Requests, 2
new". On **Contacts** and **Channels** that's how many conversations have
unread messages or missed voice messages; on **Requests**, how many
invitations and requests are waiting. Each tab keeps its place in its
list when you switch to another.

The first line of **Contacts** and **Channels** says how many are online,
such as "3 with people online" or "nobody online", and how many voice
messages you've missed there.

Each row has the conversation's name, then its details:

- for a channel: invite-only or not, how many are online, how many can
  hear, and how many messages are unread or voice messages missed;
- for a contact: online, away, busy or offline, verified, whether your
  contact request is still pending, and the same counts;
- notifications muted, voice muted, or a volume other than 100%.

Choose a row to open the conversation. Its actions are **Pin on every
device** or **Unpin on every device**, and **Pin on this phone**, **Unpin
on this phone** or **Same pin as your account**. Pinned conversations come
first.

### Requests

**Channel invitations** lists each invitation with the channel, whether
it's invite-only, and who it's from: a contact, a verified contact, or
someone you don't know. Choose **Join** or **Decline**.

**Auto-join channels from contacts** joins channels your contacts invite
you to without asking. It's off by default.

**Contact requests** lists each person who asked to be your contact.
Choose **Add contact** or **Decline**.

## More options

**More options**, at the top right, changes with the tab you're on. On
every tab, in this order:

- **Create channel…**: a name, **Invite-only**, on by default, where only
  people invited, or with the channel's link, can join; a talk time limit;
  a welcome message; and people to invite.
- **Find a channel…**: join a public channel on your server, by name.
- **Add contact…**: by address. They get a contact request, and become a
  contact when they accept.
- **Join with a link…**, on **Channels** and **Requests** only: a
  channel's link, or an invitation to a server, pasted or scanned.
- **Sort conversations…**, on **Contacts** and **Channels** only: in the
  order added, by name, online first, or most recent first, on this phone
  or on every device.
- **Status…**: Available, Away, Busy (no notifications) or Invisible
  (shown as offline, but you still hear and can be heard), and a status
  message.
- **Deafen** or **Undeafen**: hear no one in any conversation until you
  turn it back on.
- **Turn on voice activity** or **Turn off voice activity**: see
  [voice activity](settings.md#input).
- **Message of the day**: the server's message, if it has one.
- For server staff: **Reports** (moderators and above), **Server
  settings** (owners) and **Server staff**, all its pages. See
  [server and channel staff](staff.md).
- **Settings**.
- **Help**: this guide, in your browser. If no browser can open it, its
  address is shown instead.
- **About Heimdall**: see [About Heimdall](#about-heimdall).
- **Exit**: disconnects and closes Heimdall. You stay logged in.

Your server may give you a test contact, read as "test contact, plays back
what you say", for trying your microphone and sound.

On a wide screen, such as a tablet or an unfolded phone, the tabs and the
open conversation are side by side, as two panes named **Conversations**
and the conversation's name. The divider between them can be made
**Narrower** or **Wider**.

## About Heimdall

**About Heimdall**, in **More options** and at the bottom of the login
screen, has:

- the version and the commit it was built from;
- **Very experimental**: what that means for you;
- **License**: the copyright, Heimdall's license, and **Licenses**, which
  lists the license of Heimdall and of each part it includes, with what each
  covers. Choose one to read it;
- **Help and source**: **User guide**, **Report a problem** and **Source
  code**, each opened in your browser. If no browser can open it, the
  address is shown instead.

## A conversation

A conversation has, from top to bottom:

1. **Back** (on a narrow screen) and **Conversation options**.
2. The history: messages and voice messages, oldest first, newest at the
   bottom. "No messages yet." when there are none.
3. **Message to** the conversation, with **Insert emoji**, and **Send**.
4. The talk button.

### Talking

The talk button is read as **Talk to** and the conversation's name, and
as **Talking to** while you talk. By default you hold it to talk and
release to stop; a double tap locks talking on until the next press. In
**Settings** > **Push to talk** you can make one press start and the next
stop instead. If the button has no conversation, it says **Choose a
channel or contact**.

Talk tones say when the channel is yours, when someone else starts and
stops, and when you can't talk, such as when someone else is talking. A
channel or the server can set a talk time limit; when it's reached, your
talking stops and you're told why.

The last conversation you opened stays the one you talk to from the
notification, a headset button, or voice activity, even after you go back
to the tabs.

### The history

Each item has who, when, and what they said, and for a voice message how
long it is. Its reactions follow it, each a button that adds or removes
yours.

An item's actions are **Reply**, **Play** (for voice), and **Message
actions**. Choosing the item plays a voice message. **Message actions**
opens a sheet with:

- a row of quick reactions, and **Custom reaction** for any emoji or word;
- **Reply**, **Play**, **Copy**;
- **See who reacted**;
- **Report**, for someone else's message: see
  [reporting](#reporting-someone).

While replying, the field says **Replying to** and the message, with
**Cancel reply**.

By default, new messages in every conversation are read aloud as they
arrive, such as "Kim in Lobby: on my way"; see
[read aloud](settings.md#accessibility).

### Conversation options

- **Play** and the number missed, or **Stop playing**: plays the voice
  messages you missed, in order, at the speed set in **Settings** >
  **Output**.
- **Mute notifications** or **Unmute notifications**: no notifications or
  read-aloud messages from this conversation. Voice still plays.
- **Volume**: this conversation's volume, on all your devices or on this
  phone only.
- The pin actions, as on the tabs.
- **Nudge**: a short buzz and sound on their phone.
- **Who can hear**: who's in the conversation, who's online, who's
  verified, and anyone who isn't your contact.
- **Hear only this conversation**, and **Hear all conversations** to undo
  it.
- **Mute voice** or **Unmute voice**: hear nothing from this conversation;
  messages and notifications still come.
- **Read messages aloud…**: always, never, or as the app setting says, for
  this conversation.
- For a contact: **Verify…** and **Report…**.
- For a channel: **Share link…**, **Invite someone…**, and **Manage
  channel…** if you're on its staff.
- **Delete history…**: deletes this conversation's history from this phone
  only. Other people keep their copies.
- **Remove contact…** or **Leave channel…**.

### Verifying a contact

**Verify…** shows your words and theirs. Compare them with your contact,
by voice or in person. If they match, nobody is listening in between:
choose **Mark as verified**. If a verified
contact's keys change, Heimdall tells you, and you can **Accept their new
keys** once you've checked the words again.

### Reporting someone

**Report…** on a contact, or **Report** on someone's message, sends a
report to the server's moderators, with your reason. A reported message
goes with it as its text. The moderators see the report, who it's about,
and the conversation's name.

## Headsets

When a headset connects or disconnects, Heimdall says its name and
"connected" or "disconnected". A headset's
button can talk to the open conversation: in **Settings** > **Push to
talk**, choose **Press to start and stop**, which works with most
Bluetooth headsets, or **Hold to talk**, for headsets that send both press
and release, as wired ones do. Which microphone and output Heimdall uses is
in **Settings** > **Input** and **Output**.

## Notifications

Heimdall has three kinds of notification, each of which you can change in
Android's settings for Heimdall:

- **Connection**: the ongoing one, while Heimdall runs in the background.
- **Messages and requests**: messages, reactions to yours, nudges, contact
  requests and invites, while Heimdall isn't on screen. Never for
  conversations with notifications muted, or while you're Busy.
- **Action needed**: things you need to do, such as opening Heimdall once
  after the phone restarts.

The Connection notification has **Talk to** or **Stop talking** for the
conversation you last opened, a **Reply** field for a message to it, which
asks you to unlock the phone first, and **Exit**.
