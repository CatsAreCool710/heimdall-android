// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One item of a conversation's history on this device (hermod-core's `HistoryItem`). */
@Serializable
data class HistoryItem(
    /** This device's number for it. */
    val id: Long,
    /** When it was sent, in seconds since 1970. */
    val at: Long,
    /** Who sent it: their address. */
    val from: String = "",
    /** Who sent it, as the user knows them ("You" for one's own). */
    val name: String = "",
    val own: Boolean = false,
    @Serializable(with = KindSerializer::class) val kind: Kind,
    @Serializable(with = ReplySerializer::class) val reply: Reply? = null,
    /** Reactions to it, in the order they came. */
    val reactions: List<Reaction> = emptyList(),
    /** How it reads, as the engine words it for the desktop too: "Kim, 14:02: on my way". */
    val line: String = "",
    /** What it says in short, for showing what a reply answers. */
    val excerpt: String = "",
    /** For a message, what is read out as it comes: "Kim in Lobby: on my way". */
    val announcement: String? = null,
    /** The server's number for it; 0 for one the server never had, which only this device can delete. */
    val seq: Long = 0,
    /** The engine's JSON for it, to word its line again as its time ages. */
    @kotlinx.serialization.Transient val json: String = "",
) {
    /**
     * Its line as it reads now: the engine words it again, since "14:02" becomes "Mon 14:02"
     * as days pass. The line it came with, if that cannot be done.
     */
    fun lineNow(): String {
        if (json.isEmpty()) return line
        return runCatching { uniffi.hermod_mobile.historyLine(json) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: line
    }

    /** One reaction: who (their address, and as the user knows them, "You" for one's own) and what. */
    @Serializable
    data class Reaction(val from: String = "", val name: String = "", val own: Boolean = false, val emoji: String)

    /** Whether this device's account reacted with [emoji]. */
    fun ownReaction(emoji: String) = reactions.any { it.own && it.emoji == emoji }

    @Serializable
    sealed interface Kind {
        @Serializable @SerialName("Text")
        data class Text(val text: String = "") : Kind
        @Serializable @SerialName("Voice")
        data class Voice(val millis: Int = 0, val heard: Boolean = false, val downloaded: Boolean = false) : Kind
    }

    /** What a reply answers, as far as this device knows it. */
    @Serializable
    sealed interface Reply {
        @Serializable @SerialName("Known")
        data class Known(val id: Long, val name: String = "", val own: Boolean = false, val excerpt: String = "") : Reply
        @Serializable @SerialName("Deleted")
        data object Deleted : Reply
        @Serializable @SerialName("Unknown")
        data object Unknown : Reply
    }

    val isMissed get() = kind is Kind.Voice && !kind.heard

    companion object {
        /** From the engine's JSON for one item. */
        fun parse(element: JsonElement): HistoryItem =
            EngineEvent.json.decodeFromJsonElement(serializer(), element).copy(json = element.toString())
    }
}

/**
 * A Rust enum as serde writes it, `{"Voice":{...}}` or `"Deleted"`, read as kotlinx's
 * polymorphic form, with its variant in "type". A variant this app does not know is [unknown].
 */
private open class RustEnum<T : Any>(of: KSerializer<T>, private val known: Set<String>, private val unknown: String?) :
    JsonTransformingSerializer<T>(of) {
    override fun transformDeserialize(element: JsonElement): JsonElement {
        val (variant, body) = when (element) {
            is JsonPrimitive -> element.content to null
            is JsonObject -> element.entries.single().let { (k, v) -> k to (v as? JsonObject) }
            else -> return element
        }
        val name = if (variant in known) variant else unknown ?: variant
        return buildJsonObject {
            put("type", name)
            if (name == variant) body?.forEach { (k, v) -> put(k, v) }
        }
    }
}

private object KindSerializer : RustEnum<HistoryItem.Kind>(HistoryItem.Kind.serializer(), setOf("Text", "Voice"), "Text")

/** A reply as the engine sends it, `{"original": ...}`, with what it answers inside. */
private object ReplySerializer : RustEnum<HistoryItem.Reply>(
    HistoryItem.Reply.serializer(), setOf("Known", "Deleted"), "Unknown",
) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        super.transformDeserialize((element as? JsonObject)?.get("original") ?: element)
}

/**
 * Puts [item] in [shown], as hermod-core's `history::place`: in its place when it is there, at
 * the end when it is new, and not at all when it is older than everything shown.
 */
fun place(shown: List<HistoryItem>, item: HistoryItem): List<HistoryItem> {
    val at = shown.indexOfFirst { it.id == item.id }
    if (at >= 0) return shown.toMutableList().also { it[at] = item }
    if (shown.isNotEmpty() && item.id < shown.minOf { it.id }) return shown
    return shown + item
}
