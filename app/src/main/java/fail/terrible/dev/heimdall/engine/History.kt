// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One item of a conversation's history on this device (heimdall-core's `HistoryItem`). */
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
) {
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
        fun parse(element: JsonElement): HistoryItem = EngineEvent.json.decodeFromJsonElement(serializer(), element)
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
 * Puts [item] in [shown], as heimdall-core's `history::place`: in its place when it is there, at
 * the end when it is new, and not at all when it is older than everything shown.
 */
fun place(shown: List<HistoryItem>, item: HistoryItem): List<HistoryItem> {
    val at = shown.indexOfFirst { it.id == item.id }
    if (at >= 0) return shown.toMutableList().also { it[at] = item }
    if (shown.isNotEmpty() && item.id < shown.minOf { it.id }) return shown
    return shown + item
}
