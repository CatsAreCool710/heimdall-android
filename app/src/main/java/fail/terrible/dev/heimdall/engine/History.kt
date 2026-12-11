// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** One item of a conversation's history on this device (heimdall-core's `HistoryItem`). */
data class HistoryItem(
    /** This device's number for it. */
    val id: Long,
    /** When it was sent, in seconds since 1970. */
    val at: Long,
    /** Who sent it: their address. */
    val from: String,
    /** Who sent it, as the user knows them ("You" for one's own). */
    val name: String,
    val own: Boolean,
    val kind: Kind,
    val reply: Reply? = null,
    /** Reactions to it, in the order they came. */
    val reactions: List<Reaction> = emptyList(),
) {
    /** One reaction: who (their address, and as the user knows them, "You" for one's own) and what. */
    data class Reaction(val from: String, val name: String, val own: Boolean, val emoji: String)

    /** Whether this device's account reacted with [emoji]. */
    fun ownReaction(emoji: String) = reactions.any { it.own && it.emoji == emoji }

    sealed interface Kind {
        data class Text(val text: String) : Kind
        data class Voice(val millis: Int, val heard: Boolean, val downloaded: Boolean) : Kind
    }

    /** What a reply answers, as far as this device knows it. */
    sealed interface Reply {
        data class Known(val id: Long, val name: String, val own: Boolean, val excerpt: String) : Reply
        data object Deleted : Reply
        data object Unknown : Reply
    }

    val isMissed get() = kind is Kind.Voice && !kind.heard

    companion object {
        /** From the engine's JSON for one item. */
        fun parse(element: JsonElement): HistoryItem {
            val o = element as JsonObject
            return HistoryItem(
                id = o.long("id"),
                at = o.long("at"),
                from = o.text("from"),
                name = o.text("name"),
                own = o.bool("own"),
                kind = kind(o["kind"]),
                reply = (o["reply"] as? JsonObject)?.let { reply(it["original"]) },
                reactions = (o["reactions"] as? JsonArray).orEmpty().mapNotNull { r ->
                    (r as? JsonObject)?.let { Reaction(it.text("from"), it.text("name"), it.bool("own"), it.text("emoji")) }
                },
            )
        }

        private fun kind(element: JsonElement?): Kind {
            val (name, body) = (element as JsonObject).entries.single()
            val b = body as JsonObject
            return when (name) {
                "Voice" -> Kind.Voice(
                    millis = b["millis"]?.jsonPrimitive?.intOrNull ?: 0,
                    heard = b.bool("heard"),
                    downloaded = b.bool("downloaded"),
                )
                else -> Kind.Text(b.text("text"))
            }
        }

        private fun reply(element: JsonElement?): Reply = when (element) {
            is JsonPrimitive -> if (element.content == "Deleted") Reply.Deleted else Reply.Unknown
            is JsonObject -> element["Known"]?.let { k ->
                val o = k as JsonObject
                Reply.Known(o.long("id"), o.text("name"), o.bool("own"), o.text("excerpt"))
            } ?: Reply.Unknown
            else -> Reply.Unknown
        }

        private fun JsonObject.long(key: String) = this[key]?.jsonPrimitive?.longOrNull ?: 0L
        private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
        private fun JsonObject.bool(key: String) = this[key]?.jsonPrimitive?.booleanOrNull ?: false
    }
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
