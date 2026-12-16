// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.runtime.mutableStateMapOf
import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.Contact
import fail.terrible.dev.hermod.engine.SortOrder
import fail.terrible.dev.hermod.engine.Target

/**
 * What a list shows: all its conversations, or those with someone online. Unread only waits for
 * read marks, which give every device the same unread counts.
 */
enum class ListShow { ALL, UNREAD, ONLINE }

/**
 * Sort and show's view of the lists: a filter is a view, not a setting. Each tab has its own, on
 * this phone, kept until changed or until Hermod starts again, never saved: a filter that
 * survived a restart would hide conversations without saying so.
 */
object ListFilter {
    private val shown = mutableStateMapOf<MainTab, ListShow>()

    fun of(tab: MainTab): ListShow = shown[tab] ?: ListShow.ALL

    fun set(tab: MainTab, show: ListShow) { shown[tab] = show }

    /** Whether a channel has someone online, as its tab counts them. */
    fun online(c: Channel) = c.online > 0

    /** Whether a contact is online, as its tab counts them: Echo always answers. */
    fun online(c: Contact) = c.isEcho || (c.mutual && c.online)

    /**
     * [items] as [show] has them, in their order, pinned ones too. The conversation [kept] (the
     * one open) stays, so it is never taken from under the user.
     */
    fun <T> filter(
        items: List<T>,
        show: ListShow,
        target: (T) -> Target,
        online: (T) -> Boolean,
        kept: Target?,
        waiting: (T) -> Boolean = { false },
    ): List<T> = when (show) {
        ListShow.ALL -> items
        ListShow.UNREAD -> items.filter { waiting(it) || target(it) == kept }
        ListShow.ONLINE -> items.filter { online(it) || target(it) == kept }
    }

    /** Whether anything waits in [target]: unread messages or missed voice messages, on every device of the account. */
    fun waiting(target: Target, missed: Map<Target, Int>, unread: Map<Target, Int>): Boolean =
        (missed[target] ?: 0) > 0 || (unread[target] ?: 0) > 0

    /** The orders in Sort by, most used first. */
    val orders = listOf(SortOrder.RECENT, SortOrder.NAME, SortOrder.ONLINE_FIRST, SortOrder.ADDED)
}
