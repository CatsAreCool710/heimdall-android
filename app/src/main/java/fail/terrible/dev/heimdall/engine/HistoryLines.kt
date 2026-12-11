// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * How history items read, worded as heimdall-core's `HistoryItem::line` words them, so the phone
 * and the desktop say the same: "Kim, 14:02: on my way", "Kim, 14:02, replying to Sam, "where are
 * you": on my way", or "Kim, 14:02, voice, 8 seconds, missed". English, as the engine's own lines.
 */
object HistoryLines {
    fun line(item: HistoryItem, now: Long = System.currentTimeMillis()): String {
        val line = bare(item, now)
        return reactionsWords(item)?.let { "$line. $it" } ?: line
    }

    /**
     * Its reactions, as the desktop says them: "Reactions: 👍 from Sam and you; ❤️ from Kim",
     * grouped by emoji in the order they came; null when it has none.
     */
    fun reactionsWords(item: HistoryItem): String? {
        if (item.reactions.isEmpty()) return null
        val groups = LinkedHashMap<String, MutableList<String>>()
        for (r in item.reactions) groups.getOrPut(r.emoji) { mutableListOf() } += r.name
        return "Reactions: " + groups.entries.joinToString("; ") { (emoji, names) -> "$emoji from ${andList(names)}" }
    }

    private fun andList(names: List<String>): String =
        if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString(", ") + " and " + names.last()

    private fun bare(item: HistoryItem, now: Long): String {
        val whenSaid = whenSaid(item.at, now)
        return when (val k = item.kind) {
            is HistoryItem.Kind.Text -> {
                val lead = leadIn(item.reply)
                if (lead == null) "${item.name}, $whenSaid: ${k.text}" else "${item.name}, $whenSaid, $lead: ${k.text}"
            }
            is HistoryItem.Kind.Voice -> buildString {
                append("${item.name}, $whenSaid, ${voice(k.millis)}")
                if (!k.heard) append(", missed")
                if (!k.downloaded) append(", not downloaded")
            }
        }
    }

    /** `replying to Sam, "on my way"`, or null for an item that answers none. */
    fun leadIn(reply: HistoryItem.Reply?): String? = when (reply) {
        null -> null
        is HistoryItem.Reply.Known -> "replying to ${if (reply.own) "you" else reply.name}, \"${reply.excerpt}\""
        HistoryItem.Reply.Deleted -> "replying to a deleted message"
        HistoryItem.Reply.Unknown -> "replying to a message this phone does not have"
    }

    /** What an item says in short, for the line that shows what is being answered. */
    fun excerpt(item: HistoryItem): String = when (val k = item.kind) {
        is HistoryItem.Kind.Text -> k.text.trim().let { if (it.length > 60) it.take(60) + "…" else it }
        is HistoryItem.Kind.Voice -> voice(k.millis)
    }

    private fun voice(millis: Int): String {
        val secs = (millis + 999) / 1000
        return "voice, $secs second${if (secs == 1) "" else "s"}"
    }

    /** "14:02" today, "Mon 14:02" this week, "3 Mar 14:02" this year, else with the year. */
    fun whenSaid(at: Long, now: Long): String {
        val then = Calendar.getInstance().apply { timeInMillis = at * 1000 }
        val today = Calendar.getInstance().apply { timeInMillis = now }
        val days = ((startOfDay(today) - startOfDay(then)) / 86_400_000L)
        val pattern = when {
            days == 0L -> "HH:mm"
            days in 1..6 && then.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> "EEE HH:mm"
            then.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> "d MMM HH:mm"
            else -> "d MMM yyyy HH:mm"
        }
        return SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(at * 1000))
    }

    private fun startOfDay(c: Calendar): Long = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
