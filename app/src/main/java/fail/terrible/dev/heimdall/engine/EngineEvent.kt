// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * The engine's events, as the control socket's JSON (heimdall-core's `Event`): a bare string for
 * those without fields, such as `"Reconnecting"`, else `{"Name": fields}`. Only what the app shows
 * so far is read; the rest arrive as [Other], by name.
 */
sealed interface EngineEvent {
    data class Connected(
        val name: String,
        val address: String,
        val server: String,
        val resumed: Boolean,
        val admin: Boolean = false,
        val owner: Boolean = false,
        val web: Boolean = true,
    ) : EngineEvent
    /** This account became, or stopped being, a server admin or owner. */
    data class AdminChanged(val admin: Boolean, val owner: Boolean) : EngineEvent
    /** The server's administration, for its admins. */
    data class Admin(val state: AdminState) : EngineEvent
    /** Channel invitations waiting for an answer, and whether contacts' invitations are taken at once. */
    data class Invitations(val waiting: List<Invitation>, val autoJoin: Boolean) : EngineEvent
    /** People asking to add this account as a contact. */
    data class ContactRequests(val waiting: List<ContactRequest>) : EngineEvent
    data class Deafened(val on: Boolean) : EngineEvent
    /** Hands-free talking (VOX) is on or off: on login and on every change. */
    data class Vox(val on: Boolean) : EngineEvent
    /** What the server is called, if anything: at login and when its owners change it. */
    data class ServerName(val name: String?) : EngineEvent
    /** Who can hear a conversation, as asked for. */
    data class Audience(val audience: AudienceInfo) : EngineEvent
    /** A channel's link, to share. */
    data class ChannelLink(val channel: String, val link: String, val private: Boolean) : EngineEvent
    /** A contact's safety words, to compare. */
    data class SafetyWords(val contact: String, val rows: List<SafetyRow>) : EngineEvent
    /** The server's message of the day, or none. */
    data class Motd(val text: String?) : EngineEvent
    /** The server invitations this account made. */
    data class Invites(val invites: List<InviteInfo>) : EngineEvent
    /** A new server invitation: its code and link. Never logged. */
    class InviteCreated(val invite: InviteInfo, val code: String, val link: String) : EngineEvent {
        override fun toString() = "InviteCreated(${invite.id})"
    }
    data object PasswordChanged : EngineEvent
    /** How long a conversation's history is kept. */
    data class RetentionOf(val conversation: Target, val retention: Retention) : EngineEvent
    data object Reconnecting : EngineEvent
    data class Lists(val channels: List<Channel>, val contacts: List<Contact>) : EngineEvent
    data class Missed(val counts: Map<Target, Int>) : EngineEvent
    data class LoginRefused(val refusal: String) : EngineEvent
    data class SecondFactorNeeded(val totp: Boolean, val problem: String?) : EngineEvent
    data class NeedsLink(val code: String) : EngineEvent
    data object Linked : EngineEvent
    data class SignupPending(val address: String) : EngineEvent
    data class Say(val text: String) : EngineEvent
    data class Warning(val text: String) : EngineEvent
    data class Closed(val reason: String) : EngineEvent
    /** Worth a notification while Heimdall isn't in front: a message, reaction, nudge or request. */
    data class Notify(val title: String, val body: String) : EngineEvent
    /** A turn of ours started ([on]) or ended, in [to]. */
    data class Talking(val on: Boolean, val to: Target?) : EngineEvent
    /** An item of a conversation's history came or changed; [live] when a message just came. */
    data class Item(val conversation: Target, val item: HistoryItem, val live: Boolean) : EngineEvent
    /** A conversation's history on this device, oldest first. */
    data class History(val conversation: Target, val items: List<HistoryItem>) : EngineEvent
    data class ItemRemoved(val conversation: Target, val id: Long) : EngineEvent
    /** How the lists are ordered: the account's order, and this device's own, which counts when set. */
    data class Sort(val account: SortOrder, val here: SortOrder?) : EngineEvent
    /** The conversation chosen to talk to, as the engine keeps it. */
    data class TalkTargets(val selected: Target?, val lastHeard: Target?) : EngineEvent
    /** Our own status and display name, as set here or on another of our devices. */
    data class OwnStatus(val status: Status) : EngineEvent
    data class OwnProfile(val displayName: String) : EngineEvent
    /** The account's devices that stay logged in, newest first. */
    data class Devices(val devices: List<Device>) : EngineEvent
    /** A new recovery key's words, to show once. Never logged, never copied. */
    /** A one-time login for another device, for [seconds]: a secret, never logged. */
    class LoginLink(val link: String, val seconds: Int) : EngineEvent {
        override fun toString() = "LoginLink"
    }

    class RecoveryKey(val words: String) : EngineEvent {
        override fun toString() = "RecoveryKey"
    }
    /** A new device of the account waits to be linked: ask for its code. */
    data object LinkRequested : EngineEvent
    /** The server's VAPID key for pushes, after each welcome; null when it sends none. */
    data class PushKey(val key: String?) : EngineEvent
    data class Other(val name: String) : EngineEvent

    companion object {
        internal val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): EngineEvent {
            val element = json.parseToJsonElement(text)
            if (element is JsonPrimitive) {
                return when (val name = element.content) {
                    "Reconnecting" -> Reconnecting
                    "Linked" -> Linked
                    "LinkRequested" -> LinkRequested
                    "PasswordChanged" -> PasswordChanged
                    else -> Other(name)
                }
            }
            val (name, body) = (element as JsonObject).entries.single()
            return when (name) {
                "Connected" -> json.decodeFromJsonElement<ConnectedBody>(body)
                    .let { Connected(it.name, it.address, it.server, it.resumed, it.admin, it.owner, it.web) }
                "AdminChanged" -> json.decodeFromJsonElement<AdminChangedBody>(body).let { AdminChanged(it.admin, it.owner) }
                "Admin" -> Admin(json.decodeFromJsonElement<AdminState>(body))
                "Invitations" -> json.decodeFromJsonElement<InvitationsBody>(body).let { Invitations(it.waiting, it.autoJoin) }
                "ContactRequests" -> ContactRequests(json.decodeFromJsonElement<ContactRequestsBody>(body).waiting)
                "Deafened" -> Deafened(body.jsonPrimitive.booleanOrNull ?: false)
                "Vox" -> Vox(body.jsonPrimitive.booleanOrNull ?: false)
                "ServerName" -> ServerName((body as? JsonPrimitive)?.contentOrNull)
                "Audience" -> Audience(json.decodeFromJsonElement<AudienceInfo>(body))
                "ChannelLink" -> json.decodeFromJsonElement<ChannelLinkBody>(body).let { ChannelLink(it.channel, it.link, it.private) }
                "SafetyWords" -> json.decodeFromJsonElement<SafetyWordsBody>(body).let { SafetyWords(it.contact, it.words) }
                "Motd" -> Motd((body as? JsonPrimitive)?.contentOrNull)
                "Invites" -> Invites(json.decodeFromJsonElement<List<InviteInfo>>(body))
                "InviteCreated" -> json.decodeFromJsonElement<InviteCreatedBody>(body).let { InviteCreated(it.invite, it.code, it.link) }
                "Retention" -> json.decodeFromJsonElement<RetentionBody>(body).let { RetentionOf(it.conversation, it.retention) }
                "Lists" -> json.decodeFromJsonElement<ListsBody>(body).let { Lists(it.channels, it.contacts) }
                "Missed" -> Missed(
                    body.jsonArray.associate { pair ->
                        val (target, count) = pair.jsonArray
                        json.decodeFromJsonElement<Target>(target) to (count.jsonPrimitive.intOrNull ?: 0)
                    },
                )
                "LoginRefused" -> LoginRefused(body.jsonPrimitive.content)
                "SecondFactorNeeded" -> json.decodeFromJsonElement<SecondFactorBody>(body).let { SecondFactorNeeded(it.totp, it.problem) }
                "NeedsLink" -> NeedsLink(json.decodeFromJsonElement<CodeBody>(body).code)
                "SignupPending" -> SignupPending(json.decodeFromJsonElement<AddressBody>(body).address)
                "Say" -> Say(body.jsonPrimitive.content)
                "Warning" -> Warning(body.jsonPrimitive.content)
                "Closed" -> Closed(body.jsonPrimitive.content)
                "Notify" -> json.decodeFromJsonElement<NotifyBody>(body).let { Notify(it.title, it.body) }
                "OwnStatus" -> OwnStatus(json.decodeFromJsonElement<Status>(body))
                "OwnProfile" -> OwnProfile(json.decodeFromJsonElement<ProfileBody>(body).displayName)
                "Devices" -> Devices(json.decodeFromJsonElement<List<Device>>(body))
                "RecoveryKey" -> RecoveryKey(json.decodeFromJsonElement<WordsBody>(body).words)
                "LoginLink" -> json.decodeFromJsonElement<LoginLinkBody>(body).let { LoginLink(it.link, it.seconds) }
                "PushKey" -> PushKey((body as? JsonPrimitive)?.contentOrNull)
                "Talking" -> json.decodeFromJsonElement<TalkingBody>(body).let { Talking(it.on, it.to) }
                "Item" -> json.decodeFromJsonElement<ItemBody>(body).let { Item(it.conversation, HistoryItem.parse(it.item), it.live) }
                "History" -> json.decodeFromJsonElement<HistoryBody>(body).let { History(it.conversation, it.items.map(HistoryItem::parse)) }
                "ItemRemoved" -> json.decodeFromJsonElement<ItemRemovedBody>(body).let { ItemRemoved(it.conversation, it.id) }
                "Sort" -> json.decodeFromJsonElement<SortBody>(body).let { Sort(it.account, it.here) }
                "TalkTargets" -> json.decodeFromJsonElement<TalkTargetsBody>(body).let { TalkTargets(it.selected, it.lastHeard) }
                else -> Other(name)
            }
        }
    }
}

/** A conversation: a channel or a contact, by name, as commands name them. */
@Serializable
data class Target(val kind: Kind, val name: String) {
    @Serializable
    enum class Kind {
        @SerialName("channel") CHANNEL,
        @SerialName("contact") CONTACT,
    }

    /** As commands take it: `{"kind":"channel","name":"Lobby"}`. */
    fun toJson(): String = EngineEvent.json.encodeToString(serializer(), this)

    companion object {
        fun fromJson(text: String): Target = EngineEvent.json.decodeFromString(serializer(), text)
    }
}

/** What channels and contacts both have, so either is found and read the same way. */
sealed interface Conversation {
    val name: String
    val muted: Boolean
    val volume: Int?
    /** This device's own volume for it, which counts instead of [volume] when set. */
    val localVolume: Int?
    val voiceMuted: Boolean
    /** Pinned on every device (the account's). */
    val pinned: Boolean
    /** This device's own pin, which counts instead of [pinned] when set. */
    val localPinned: Boolean?
    /** Whether its messages are read aloud as they come; null follows the app's setting. */
    val readAloud: Boolean?
    val target: Target

    /** How loud it plays here, in percent; null as it comes. */
    val playVolume get() = localVolume ?: volume
}

/** A channel in the list (heimdall-proto's `ChannelInfo`). */
@Serializable
data class Channel(
    override val name: String,
    val online: Int = 0,
    @SerialName("can_hear") val canHear: Int = 0,
    val admin: Boolean = false,
    val private: Boolean = false,
    override val muted: Boolean = false,
    override val volume: Int? = null,
    @SerialName("local_volume") override val localVolume: Int? = null,
    @SerialName("voice_muted") override val voiceMuted: Boolean = false,
    override val pinned: Boolean = false,
    @SerialName("local_pinned") override val localPinned: Boolean? = null,
    @SerialName("read_aloud") override val readAloud: Boolean? = null,
) : Conversation {
    override val target get() = Target(Target.Kind.CHANNEL, name)
}

/** A contact in the list (heimdall-proto's `ContactInfo`). */
@Serializable
data class Contact(
    override val name: String,
    val address: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val online: Boolean = false,
    val mutual: Boolean = false,
    val status: Status = Status(),
    val verified: Boolean = false,
    @SerialName("can_hear") val canHear: Boolean = false,
    val strangers: List<String> = emptyList(),
    override val muted: Boolean = false,
    override val volume: Int? = null,
    @SerialName("local_volume") override val localVolume: Int? = null,
    @SerialName("voice_muted") override val voiceMuted: Boolean = false,
    override val pinned: Boolean = false,
    @SerialName("local_pinned") override val localPinned: Boolean? = null,
    @SerialName("read_aloud") override val readAloud: Boolean? = null,
    /** A program, marked as a bot by the server's admins. */
    val bot: Boolean = false,
) : Conversation {
    override val target get() = Target(Target.Kind.CONTACT, name)

    /** The built-in contact that plays back what is said to it (heimdall-proto's `ECHO`). */
    val isEcho get() = name == "Echo"
}

@Serializable
data class Status(val availability: Availability = Availability.AVAILABLE, val message: String = "")

@Serializable
enum class Availability {
    @SerialName("available") AVAILABLE,
    @SerialName("away") AWAY,
    @SerialName("busy") BUSY,
    @SerialName("invisible") INVISIBLE,
}

@Serializable
private data class ConnectedBody(
    val name: String,
    val address: String,
    val server: String,
    val resumed: Boolean = false,
    val admin: Boolean = false,
    val owner: Boolean = false,
    val web: Boolean = true,
)

@Serializable
private data class AdminChangedBody(val admin: Boolean = false, val owner: Boolean = false)

/** The server as its admins see it (the engine's `Event::Admin`). */
@Serializable
data class AdminState(
    val pending: List<PendingSignup> = emptyList(),
    val accounts: List<AccountInfo> = emptyList(),
    val bots: List<PendingBot> = emptyList(),
    val settings: ServerSettings = ServerSettings(),
)

/** What a server's owners change from the apps (heimdall-proto's `ServerSettings`). */
@Serializable
data class ServerSettings(
    val name: String? = null,
    val signups: SignupMode = SignupMode.CLOSED,
    /** The longest turn anywhere, in seconds. */
    @SerialName("talk_seconds") val talkSeconds: Int = 60,
    /** The most history kept for those who were away. */
    val history: Retention = Retention(0, 0, 0, 0),
    val invites: InviteRules = InviteRules(),
    /** Days an announcement waits for those not logged in. */
    @SerialName("announcement_days") val announcementDays: Int = 7,
)

/** Who may make server invitations, and for how long. */
@Serializable
data class InviteRules(
    /** Every account may invite, one person per invitation. */
    val members: Boolean = false,
    val days: Int = 7,
    @SerialName("per_member") val perMember: Int = 0,
)

/** Who may create an account on the server. */
@Serializable
enum class SignupMode {
    @SerialName("closed") CLOSED,
    @SerialName("approval") APPROVAL,
    @SerialName("open") OPEN,
}

@Serializable
data class PendingSignup(val name: String, val note: String = "", @SerialName("requested_at") val requestedAt: Long = 0)

@Serializable
data class PendingBot(val name: String, val about: String = "", @SerialName("requested_at") val requestedAt: Long = 0)

@Serializable
data class AccountInfo(
    val name: String,
    val admin: Boolean = false,
    val owner: Boolean = false,
    val disabled: Boolean = false,
    val bot: Boolean = false,
)

/** An invitation to a channel, waiting for an answer. */
@Serializable
data class Invitation(
    val id: String,
    val from: String,
    val channel: String,
    val private: Boolean = false,
    /** From a contact. */
    val contact: Boolean = false,
    /** From a contact whose safety words were compared. */
    val verified: Boolean = false,
)

@Serializable
private data class InvitationsBody(val waiting: List<Invitation> = emptyList(), @SerialName("auto_join") val autoJoin: Boolean = false)

/** Someone asking to add this account as a contact. */
@Serializable
data class ContactRequest(
    val name: String,
    val address: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val since: Long = 0,
)

@Serializable
private data class ContactRequestsBody(val waiting: List<ContactRequest> = emptyList())

/** Who can hear a conversation. */
@Serializable
data class AudienceInfo(
    val conversation: Target,
    val hearers: List<Hearer> = emptyList(),
    val online: Int = 0,
    val strangers: List<String> = emptyList(),
)

@Serializable
data class Hearer(
    val address: String,
    @SerialName("display_name") val displayName: String? = null,
    val devices: Int = 0,
    val bot: Boolean = false,
    val verified: Boolean = false,
    val online: Boolean = false,
)

@Serializable
private data class ChannelLinkBody(val channel: String, val link: String, val private: Boolean = false)

/** One side's safety words, for a contact. */
@Serializable
data class SafetyRow(val address: String, val own: Boolean = false, val words: List<String> = emptyList())

@Serializable
private data class SafetyWordsBody(val contact: String, val words: List<SafetyRow> = emptyList())

/** A server invitation this account made. */
@Serializable
data class InviteInfo(
    val id: Long,
    @SerialName("uses_left") val usesLeft: Int = 0,
    val used: Int = 0,
    @SerialName("created_at") val createdAt: Long = 0,
    @SerialName("expires_at") val expiresAt: Long = 0,
    val by: String? = null,
)

@Serializable
private class InviteCreatedBody(val invite: InviteInfo, val code: String, val link: String)


/** How long history is kept: days and count of text messages, hours and count of voice turns. */
@Serializable
data class Retention(
    @SerialName("text_days") val textDays: Int,
    @SerialName("text_count") val textCount: Int,
    @SerialName("voice_hours") val voiceHours: Int,
    @SerialName("voice_count") val voiceCount: Int,
)

@Serializable
private data class RetentionBody(val conversation: Target, val retention: Retention)

@Serializable
private data class ListsBody(val channels: List<Channel> = emptyList(), val contacts: List<Contact> = emptyList())

/** How the engine orders the lists (heimdall-proto's `SortOrder`). They come already in order. */
@Serializable
enum class SortOrder {
    @SerialName("added") ADDED,
    @SerialName("name") NAME,
    @SerialName("online_first") ONLINE_FIRST,
    @SerialName("recent") RECENT,
    ;

    /** As commands take it, such as `"name"`. */
    fun toJson(): String = EngineEvent.json.encodeToString(serializer(), this)
}

@Serializable
private class SortBody(val account: SortOrder = SortOrder.ADDED, val here: SortOrder? = null)

/** A device of the account that stays logged in. */
@Serializable
data class Device(
    val id: Long,
    val name: String,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("last_seen") val lastSeen: Long? = null,
    @SerialName("this_device") val thisDevice: Boolean = false,
)

// The bodies of the events that carry an object, as the engine writes them.
@Serializable private class SecondFactorBody(val totp: Boolean = false, val problem: String? = null)
@Serializable private class CodeBody(val code: String = "")
@Serializable private class AddressBody(val address: String = "")
@Serializable private class NotifyBody(val title: String = "", val body: String = "")
@Serializable private class ProfileBody(@SerialName("display_name") val displayName: String = "")
@Serializable private class WordsBody(val words: String = "")
@Serializable private class LoginLinkBody(val link: String = "", val seconds: Int = 0)
@Serializable private class TalkingBody(val on: Boolean = false, val to: Target? = null)
@Serializable private class ItemBody(val conversation: Target, val item: JsonElement, val live: Boolean = false)
@Serializable private class HistoryBody(val conversation: Target, val items: List<JsonElement> = emptyList())
@Serializable private class ItemRemovedBody(val conversation: Target, val id: Long = 0)
@Serializable private class TalkTargetsBody(val selected: Target? = null, @SerialName("last_heard") val lastHeard: Target? = null)
