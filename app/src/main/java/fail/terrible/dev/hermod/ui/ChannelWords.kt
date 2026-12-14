// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Channel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** How channels and people are named, so two of one name are never taken for each other. */
object ChannelWords {
    /**
     * A channel as said and shown everywhere, never with its `#` or `&` and always with its kind:
     * "test, public, this server only", "test on example.org, private, made by Kim", a nickname
     * first. The engine words it (hermod-core's `channel_spoken`), so every app says the same;
     * its bare name if the engine can't.
     */
    fun spoken(c: Channel): String = runCatching { uniffi.hermod_mobile.channelSpoken(spokenJson(c)) }
        .getOrNull()?.ifEmpty { null } ?: c.name

    /** The fields of hermod-proto's `ChannelInfo` that its wording reads. */
    internal fun spokenJson(c: Channel): String = buildJsonObject {
        put("name", c.name)
        put("online", c.online)
        put("private", c.private)
        put("local", c.local)
        c.on?.let { put("on", it) }
        c.maker?.let { put("maker", it) }
        c.makerName?.let { put("maker_name", it) }
        c.nickname?.let { put("nickname", it) }
    }.toString()

    /**
     * A person: their name, and their server when it isn't this account's, as "Kim (example.net)";
     * without a display name, their address on another server and their name on this one.
     */
    fun person(displayName: String?, address: String, ownDomain: String?): String {
        val name = address.substringBefore('@')
        val domain = address.substringAfter('@', "").ifEmpty { null }
        val remote = domain != null && ownDomain != null && !domain.equals(ownDomain, ignoreCase = true)
        return when {
            displayName != null && remote -> "$displayName ($domain)"
            displayName != null -> displayName
            remote -> address
            else -> name
        }
    }

    /** A moment in Unix seconds: its time today, else its weekday and time within a week, else its date. */
    fun time(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String {
        val then = Instant.ofEpochSecond(at).atZone(zone)
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val clock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(then)
        return when {
            then.toLocalDate() == today -> clock
            then.toLocalDate().isBefore(today.plusDays(7)) && !then.toLocalDate().isBefore(today) ->
                DateTimeFormatter.ofPattern("EEE", locale).format(then) + " " + clock
            else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(then) + " " + clock
        }
    }
}
