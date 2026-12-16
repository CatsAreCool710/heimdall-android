// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.Contact
import fail.terrible.dev.hermod.engine.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sort and show's filter: a view of each tab, which never hides the conversation open. */
class ListFilterTest {
    private val lobby = Channel(name = "Lobby", online = 2)
    private val den = Channel(name = "Den", online = 0, pinned = true)
    private val team = Channel(name = "Team", online = 1)

    @Test
    fun onlineOnlyKeepsTheOrderAndDropsTheRestPinnedOrNot() {
        val all = listOf(den, lobby, team)
        assertEquals(all, ListFilter.filter(all, ListShow.ALL, { it.target }, ListFilter::online, null))
        assertEquals(listOf(lobby, team), ListFilter.filter(all, ListShow.ONLINE, { it.target }, ListFilter::online, null))
    }

    @Test
    fun unreadOnlyKeepsWhatWaitsUnreadOrMissed() {
        val all = listOf(den, lobby, team)
        val missed = mapOf(lobby.target to 1)
        val unread = mapOf(team.target to 2, den.target to 0)
        val waits = { c: Channel -> ListFilter.waiting(c.target, missed, unread) }
        assertEquals(listOf(lobby, team), ListFilter.filter(all, ListShow.UNREAD, { it.target }, ListFilter::online, null, waits))
        assertEquals(listOf(den, lobby, team), ListFilter.filter(all, ListShow.UNREAD, { it.target }, ListFilter::online, den.target, waits))
    }

    @Test
    fun theOpenConversationStays() {
        val all = listOf(den, lobby)
        assertEquals(all, ListFilter.filter(all, ListShow.ONLINE, { it.target }, ListFilter::online, den.target))
    }

    @Test
    fun contactsOnlineAreMutualAndOnlineAndEchoAlwaysIs() {
        assertTrue(ListFilter.online(Contact(name = "kim", mutual = true, online = true)))
        assertFalse(ListFilter.online(Contact(name = "sam", mutual = false, online = true)))
        assertFalse(ListFilter.online(Contact(name = "ana", mutual = true, online = false)))
    }

    @Test
    fun eachTabHasItsOwnFilterStartingWithAll() {
        assertEquals(ListShow.ALL, ListFilter.of(MainTab.LOCAL))
        ListFilter.set(MainTab.PUBLIC, ListShow.ONLINE)
        assertEquals(ListShow.ONLINE, ListFilter.of(MainTab.PUBLIC))
        assertEquals(ListShow.ALL, ListFilter.of(MainTab.LOCAL))
        ListFilter.set(MainTab.PUBLIC, ListShow.ALL)
    }

    @Test
    fun mostRecentFirstLeadsSortBy() {
        assertEquals(SortOrder.RECENT, ListFilter.orders.first())
        assertEquals(SortOrder.entries.toSet(), ListFilter.orders.toSet())
    }
}
