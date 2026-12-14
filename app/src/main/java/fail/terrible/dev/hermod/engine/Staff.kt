// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * What a place on the staff may do, as the engine decides it: the app offers each person only what
 * their role on the server, or their level on a channel, reaches, and keeps no rules of its own.
 */
object Staff {
    /** Whether [role] on the server may make the admin request [action] with [fields]. */
    fun may(role: Role?, action: String, fields: JsonObjectBuilder.() -> Unit = {}): Boolean {
        role ?: return false
        val request = buildJsonObject { put("action", action); fields() }
        return needed(runCatching { uniffi.hermod_mobile.adminRequestNeeds(request.toString()) }.getOrNull())
            ?.let(role::reaches) ?: false
    }

    /** Whether [level] on a channel's staff may do [what], the engine's `Moderate`. */
    fun mayModerate(level: Role?, what: JsonElement): Boolean {
        level ?: return false
        return needed(runCatching { uniffi.hermod_mobile.moderateNeeds(what.toString()) }.getOrNull())
            ?.let(level::reaches) ?: false
    }

    private fun needed(word: String?): Role? = word?.let { w -> Role.entries.firstOrNull { it.word == w } }
}
