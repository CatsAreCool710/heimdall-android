// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.content.res.Resources
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Availability
import fail.terrible.dev.heimdall.engine.Channel
import fail.terrible.dev.heimdall.engine.Contact

/**
 * What a list row says after its name, in the desktop app's words and order: "channel, 3 can
 * hear, 1 online, muted, 2 missed". The name comes first, on its own, so it is heard before the
 * rest.
 */
object ConversationRows {
    fun channel(res: Resources, c: Channel, missed: Int): String = buildList {
        add(res.getString(if (c.private) R.string.row_private_channel else R.string.row_channel))
        add(if (c.canHear == 0) res.getString(R.string.row_nobody_hears) else res.getString(R.string.row_can_hear, c.canHear))
        add(if (c.online == 0) res.getString(R.string.row_nobody_online) else res.getString(R.string.row_online_count, c.online))
        if (c.muted) add(res.getString(R.string.row_muted))
        if (c.voiceMuted) add(res.getString(R.string.row_voices_muted))
        volume(res, c.playVolume)?.let(::add)
        if (missed > 0) add(res.getString(R.string.row_missed, missed))
    }.joinToString(", ")

    fun contact(res: Resources, c: Contact, missed: Int): String = buildList {
        if (c.isEcho) {
            add(res.getString(R.string.row_echo))
        } else {
            if (c.displayName != null && c.address.isNotEmpty()) add(c.address)
            add(
                when {
                    !c.mutual -> res.getString(R.string.row_not_mutual)
                    !c.online -> res.getString(R.string.row_offline)
                    else -> res.getString(R.string.row_online)
                },
            )
            if (c.mutual && c.online) {
                when (c.status.availability) {
                    Availability.AWAY -> add(res.getString(R.string.row_away))
                    Availability.BUSY -> add(res.getString(R.string.row_busy))
                    else -> {}
                }
                if (c.status.message.isNotEmpty()) add(c.status.message)
            }
            if (c.verified) add(res.getString(R.string.row_verified))
            if (c.strangers.isNotEmpty()) add(res.getString(R.string.row_stranger))
            if (c.muted) add(res.getString(R.string.row_muted))
            if (c.voiceMuted) add(res.getString(R.string.row_voices_muted))
            volume(res, c.playVolume)?.let(::add)
        }
        if (missed > 0) add(res.getString(R.string.row_missed, missed))
    }.joinToString(", ")

    /** The name a contact is shown by: their display name, else their name. */
    fun contactName(c: Contact): String = c.displayName ?: c.name

    private fun volume(res: Resources, volume: Int?): String? =
        volume?.takeIf { it != 100 }?.let { res.getString(R.string.row_volume, it) }
}
