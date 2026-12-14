// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** How the account listens to its channels (hermod-core's `ListenMode`). */
enum class ListenMode(val word: String) { ALL("all"), ONE("one"), SCAN("scan") }

/** How a change of where the push-to-talk key talks is said (`SwitchAnnounce`). */
enum class SwitchAnnounce(val word: String) { SPEECH("speech"), SOUND("sound"), OFF("off") }

/**
 * The scan settings as a dialog keeps them before sending them in one go, as hermod-core's
 * `ListenAct::Scan`: the channels, by the names the lists use; the priority channel; the hold time.
 */
data class ScanSettings(
    val channels: List<String> = emptyList(),
    val priority: String? = null,
    val hold: Int = ListenRules.DEFAULT_HOLD,
    val announce: SwitchAnnounce = SwitchAnnounce.SPEECH,
) {
    /** A channel on or off the list; taking off the priority channel takes away the priority. */
    fun toggle(channel: String, on: Boolean): ScanSettings = if (on) {
        if (channel in channels) this else copy(channels = channels + channel)
    } else {
        copy(channels = channels - channel, priority = priority.takeIf { it != channel })
    }

    /** A priority channel goes on the list, as the engine does. */
    fun prioritize(channel: String?): ScanSettings =
        copy(priority = channel, channels = if (channel == null || channel in channels) channels else channels + channel)

    fun toJson(): JsonElement = ListenRules.act("scan", buildJsonObject {
        put("channels", buildJsonArray { channels.forEach { add(JsonPrimitive(it)) } })
        priority?.let { put("priority", it) }
        put("hold", ListenRules.hold(hold))
        put("announce", announce.word)
    })
}

object ListenRules {
    /** Seconds the push-to-talk key stays on a channel after its voice ends, to start and at most. */
    const val DEFAULT_HOLD = 4
    const val MOST_HOLD = 30

    fun hold(seconds: Int) = seconds.coerceIn(0, MOST_HOLD)

    /** A `Listen` act, as hermod-core reads it: `{"mode":"scan"}`, `{"hold":4}`. */
    fun act(name: String, value: JsonElement): JsonElement = buildJsonObject { put(name, value) }

    fun mode(mode: ListenMode) = act("mode", JsonPrimitive(mode.word))
    fun talkBack(on: Boolean) = act("talk_back", JsonPrimitive(on))
    fun holdAct(seconds: Int) = act("hold", JsonPrimitive(hold(seconds)))
    fun announce(a: SwitchAnnounce) = act("announce", JsonPrimitive(a.word))
    fun priority(channel: String?) = act("priority", channel?.let(::JsonPrimitive) ?: JsonNull)

    fun modeOf(word: String) = ListenMode.entries.firstOrNull { it.word == word } ?: ListenMode.ALL
    fun announceOf(word: String) = SwitchAnnounce.entries.firstOrNull { it.word == word } ?: SwitchAnnounce.SPEECH
}
