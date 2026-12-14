// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.ChannelKind

/**
 * What Create channel asks first: the kind of channel, as the desktop's **Kind of channel**, and
 * what each kind is sent as (hermod-core's `NewChannel`).
 */
object NewChannelKinds {
    /**
     * The members a kind holds on a server as it starts, as its description says; apps aren't told
     * a server's own numbers.
     */
    fun membersAtStart(kind: ChannelKind) = if (kind == ChannelKind.PRIVATE) 100 else 1000

    /**
     * The kind offered first: the tab's, else Private. Private when the account can't create
     * public channels, and when it's local to its server and the tab's kind is Public.
     */
    fun first(tab: ChannelKind?, publicAllowed: Boolean, localAccount: Boolean): ChannelKind = when {
        tab == null -> ChannelKind.PRIVATE
        tab != ChannelKind.PRIVATE && !publicAllowed -> ChannelKind.PRIVATE
        tab == ChannelKind.PUBLIC && localAccount -> ChannelKind.LOCAL
        else -> tab
    }

    /** The kinds offered: all three, but Public for an account local to its server. */
    fun offered(localAccount: Boolean): List<ChannelKind> =
        if (localAccount) listOf(ChannelKind.PRIVATE, ChannelKind.LOCAL)
        else listOf(ChannelKind.PRIVATE, ChannelKind.PUBLIC, ChannelKind.LOCAL)

    /**
     * What `NewChannel` is sent with: (invite_only, open). Private is invite-only, open when it
     * takes people from other servers too; Public is open; Local is neither.
     */
    fun sent(kind: ChannelKind, privateFromOtherServers: Boolean): Pair<Boolean, Boolean> = when (kind) {
        ChannelKind.PRIVATE -> true to privateFromOtherServers
        ChannelKind.PUBLIC -> false to true
        ChannelKind.LOCAL -> false to false
    }

    /** The pool a kind counts in: public and local share the public one. */
    fun pool(kind: ChannelKind) = if (kind == ChannelKind.PRIVATE) "private" else "public"
}
