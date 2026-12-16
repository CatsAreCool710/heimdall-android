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
     * The kinds offered from [tab]: its own kind alone on a channel tab, else every kind the
     * account may create, Private first. Public and Local only when the server said the account
     * may create them ([publicAllowed]), and Public never for an account local to its server.
     * Empty: nothing to create there, so Create channel isn't offered.
     */
    fun offered(tab: ChannelKind?, publicAllowed: Boolean, localAccount: Boolean): List<ChannelKind> =
        ChannelKind.entries.filter { k ->
            (tab == null || tab == k) && when (k) {
                ChannelKind.PRIVATE -> true
                ChannelKind.PUBLIC -> publicAllowed && !localAccount
                ChannelKind.LOCAL -> publicAllowed
            }
        }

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
