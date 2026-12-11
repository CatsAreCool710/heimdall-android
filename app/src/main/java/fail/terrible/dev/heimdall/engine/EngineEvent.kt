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
    data class Connected(val name: String, val address: String, val server: String, val resumed: Boolean) : EngineEvent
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
                    else -> Other(name)
                }
            }
            val (name, body) = (element as JsonObject).entries.single()
            return when (name) {
                "Connected" -> json.decodeFromJsonElement<ConnectedBody>(body)
                    .let { Connected(it.name, it.address, it.server, it.resumed) }
                "Lists" -> json.decodeFromJsonElement<ListsBody>(body).let { Lists(it.channels, it.contacts) }
                "Missed" -> Missed(
                    body.jsonArray.associate { pair ->
                        val (target, count) = pair.jsonArray
                        json.decodeFromJsonElement<Target>(target) to (count.jsonPrimitive.intOrNull ?: 0)
                    },
                )
                "LoginRefused" -> LoginRefused(body.jsonPrimitive.content)
                "SecondFactorNeeded" -> (body as JsonObject).let {
                    SecondFactorNeeded(
                        totp = it["totp"]?.jsonPrimitive?.booleanOrNull ?: false,
                        problem = it["problem"]?.jsonPrimitive?.contentOrNull,
                    )
                }
                "NeedsLink" -> NeedsLink(body.field("code"))
                "SignupPending" -> SignupPending(body.field("address"))
                "Say" -> Say(body.jsonPrimitive.content)
                "Warning" -> Warning(body.jsonPrimitive.content)
                "Closed" -> Closed(body.jsonPrimitive.content)
                "Notify" -> Notify(body.field("title"), body.field("body"))
                "OwnStatus" -> OwnStatus(json.decodeFromJsonElement<Status>(body))
                "OwnProfile" -> OwnProfile(body.field("display_name"))
                "Devices" -> Devices(json.decodeFromJsonElement<List<Device>>(body))
                "RecoveryKey" -> RecoveryKey(body.field("words"))
                "PushKey" -> PushKey((body as? JsonPrimitive)?.contentOrNull)
                "Talking" -> (body as JsonObject).let {
                    Talking(it["on"]?.jsonPrimitive?.booleanOrNull ?: false, it.target("to"))
                }
                "Item" -> (body as JsonObject).let {
                    Item(it.target("conversation")!!, HistoryItem.parse(it["item"]!!), it["live"]?.jsonPrimitive?.booleanOrNull ?: false)
                }
                "History" -> (body as JsonObject).let { o ->
                    History(o.target("conversation")!!, o["items"]!!.jsonArray.map(HistoryItem::parse))
                }
                "ItemRemoved" -> (body as JsonObject).let {
                    ItemRemoved(it.target("conversation")!!, it["id"]?.jsonPrimitive?.longOrNull ?: 0L)
                }
                "Sort" -> json.decodeFromJsonElement<SortBody>(body).let { Sort(it.account, it.here) }
                "TalkTargets" -> (body as JsonObject).let { TalkTargets(it.target("selected"), it.target("last_heard")) }
                else -> Other(name)
            }
        }

        private fun JsonObject.target(key: String): Target? =
            (this[key] as? JsonObject)?.let { json.decodeFromJsonElement<Target>(it) }

        private fun JsonElement.field(key: String): String =
            ((this as JsonObject)[key] as? JsonPrimitive)?.content.orEmpty()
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

/** A channel in the list (heimdall-proto's `ChannelInfo`). */
@Serializable
data class Channel(
    val name: String,
    val online: Int = 0,
    @SerialName("can_hear") val canHear: Int = 0,
    val admin: Boolean = false,
    val private: Boolean = false,
    val muted: Boolean = false,
    val volume: Int? = null,
    /** This device's own volume for it, which counts instead of [volume] when set. */
    @SerialName("local_volume") val localVolume: Int? = null,
    @SerialName("voice_muted") val voiceMuted: Boolean = false,
    /** Pinned on every device (the account's). */
    val pinned: Boolean = false,
    /** This device's own pin, which counts instead of [pinned] when set. */
    @SerialName("local_pinned") val localPinned: Boolean? = null,
    /** Whether its messages are read aloud as they come; null follows the app's setting. */
    @SerialName("read_aloud") val readAloud: Boolean? = null,
) {
    /** How loud it plays here, in percent; null as it comes. */
    val playVolume get() = localVolume ?: volume

    val target get() = Target(Target.Kind.CHANNEL, name)
}

/** A contact in the list (heimdall-proto's `ContactInfo`). */
@Serializable
data class Contact(
    val name: String,
    val address: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val online: Boolean = false,
    val mutual: Boolean = false,
    val status: Status = Status(),
    val verified: Boolean = false,
    @SerialName("can_hear") val canHear: Boolean = false,
    val strangers: List<String> = emptyList(),
    val muted: Boolean = false,
    val volume: Int? = null,
    /** This device's own volume for it, which counts instead of [volume] when set. */
    @SerialName("local_volume") val localVolume: Int? = null,
    @SerialName("voice_muted") val voiceMuted: Boolean = false,
    /** Pinned on every device (the account's). */
    val pinned: Boolean = false,
    /** This device's own pin, which counts instead of [pinned] when set. */
    @SerialName("local_pinned") val localPinned: Boolean? = null,
    /** Whether its messages are read aloud as they come; null follows the app's setting. */
    @SerialName("read_aloud") val readAloud: Boolean? = null,
    /** A program, marked as a bot by the server's admins. */
    val bot: Boolean = false,
) {
    /** How loud it plays here, in percent; null as it comes. */
    val playVolume get() = localVolume ?: volume

    val target get() = Target(Target.Kind.CONTACT, name)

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
)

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
