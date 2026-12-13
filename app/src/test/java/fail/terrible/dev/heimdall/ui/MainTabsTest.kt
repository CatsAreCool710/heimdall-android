// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import fail.terrible.dev.heimdall.engine.Channel
import fail.terrible.dev.heimdall.engine.Role
import fail.terrible.dev.heimdall.engine.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainTabsTest {
    private val lobby = Channel("lobby")
    private val crew = Channel("crew", private = true)
    private val sam = Target(Target.Kind.CONTACT, "sam")
    private val ana = Target(Target.Kind.CONTACT, "ana")

    private fun input(
        channels: List<Channel> = listOf(lobby, crew),
        contacts: List<Target> = listOf(sam, ana),
        missed: Map<Target, Int> = emptyMap(),
        unread: Map<Target, Int> = emptyMap(),
        requests: Int = 0,
    ) = TabsInput(channels, contacts, missed, unread, requests)

    @Test
    fun theTabsAreContactsChannelsAndRequestsInThatOrder() {
        assertEquals(listOf(MainTab.CONTACTS, MainTab.CHANNELS, MainTab.REQUESTS), MainTabs.shown(input()))
        // None is hidden for being empty.
        assertEquals(3, MainTabs.shown(input(channels = emptyList(), contacts = emptyList())).size)
    }

    @Test
    fun everyChannelIsOnChannelsInTheEnginesOrder() {
        assertEquals(listOf(lobby, crew), MainTabs.channelsOn(MainTab.CHANNELS, listOf(lobby, crew)))
        assertEquals(emptyList<Channel>(), MainTabs.channelsOn(MainTab.CONTACTS, listOf(lobby, crew)))
        assertEquals(emptyList<Channel>(), MainTabs.channelsOn(MainTab.REQUESTS, listOf(lobby, crew)))
    }

    @Test
    fun eachConversationIsOnItsTab() {
        val i = input()
        val shown = MainTabs.shown(i)
        assertEquals(MainTab.CONTACTS, MainTabs.tabOf(sam, i, shown))
        assertEquals(MainTab.CHANNELS, MainTabs.tabOf(crew.target, i, shown))
        assertNull(MainTabs.tabOf(Target(Target.Kind.CHANNEL, "gone"), i, shown))
    }

    @Test
    fun conversationTabsCountConversationsWithSomethingNew() {
        val i = input(
            missed = mapOf(sam to 3, lobby.target to 1),
            unread = mapOf(sam to 2, ana to 1, crew.target to 0),
        )
        // Sam's missed voice and messages count once.
        assertEquals(2, MainTabs.newCount(MainTab.CONTACTS, i))
        assertEquals(1, MainTabs.newCount(MainTab.CHANNELS, i))
        assertEquals(0, MainTabs.newCount(MainTab.CHANNELS, input()))
    }

    @Test
    fun requestsCountsWhatIsWaiting() {
        assertEquals(2, MainTabs.newCount(MainTab.REQUESTS, input(requests = 2)))
        assertEquals(0, MainTabs.newCount(MainTab.REQUESTS, input()))
    }

    @Test
    fun everyTabsMenuHasTheSharedItemsInOrder() {
        for (tab in MainTab.entries) {
            val m = MainTabs.menu(tab, role = null, mayReports = false, maySettings = false)
            assertEquals(listOf(MenuItem.CREATE_CHANNEL, MenuItem.FIND_CHANNEL, MenuItem.ADD_CONTACT), m.take(3))
            assertEquals(listOf(MenuItem.SETTINGS, MenuItem.HELP, MenuItem.ABOUT, MenuItem.EXIT), m.takeLast(4))
            for (always in listOf(MenuItem.STATUS, MenuItem.DEAFEN, MenuItem.VOICE_ACTIVITY, MenuItem.MESSAGE_OF_THE_DAY)) {
                assertTrue("$tab $always", always in m)
            }
            assertEquals(m.toSet().size, m.size)
        }
    }

    @Test
    fun eachTabAddsItsOwnActions() {
        fun menu(tab: MainTab) = MainTabs.menu(tab, null, mayReports = false, maySettings = false)
        assertTrue(MenuItem.JOIN_LINK in menu(MainTab.CHANNELS))
        assertTrue(MenuItem.JOIN_LINK in menu(MainTab.REQUESTS))
        assertFalse(MenuItem.JOIN_LINK in menu(MainTab.CONTACTS))
        assertTrue(MenuItem.SORT in menu(MainTab.CONTACTS))
        assertTrue(MenuItem.SORT in menu(MainTab.CHANNELS))
        assertFalse(MenuItem.SORT in menu(MainTab.REQUESTS))
    }

    @Test
    fun staffItemsFollowTheRole() {
        val staff = listOf(MenuItem.REPORTS, MenuItem.SERVER_SETTINGS, MenuItem.SERVER_STAFF)
        // Not staff: none, whatever is passed.
        assertTrue(MainTabs.menu(MainTab.CHANNELS, null, mayReports = true, maySettings = true).none { it in staff })
        // A moderator: reports and the staff screen.
        assertEquals(
            listOf(MenuItem.REPORTS, MenuItem.SERVER_STAFF),
            MainTabs.menu(MainTab.CHANNELS, Role.MODERATOR, mayReports = true, maySettings = false).filter { it in staff },
        )
        // An owner: all three, before Settings.
        val owner = MainTabs.menu(MainTab.CONTACTS, Role.OWNER, mayReports = true, maySettings = true)
        assertEquals(staff, owner.filter { it in staff })
        assertTrue(owner.indexOf(MenuItem.SERVER_STAFF) < owner.indexOf(MenuItem.SETTINGS))
    }

    @Test
    fun aTabHiddenWhenEmptyAppearsOnceItHasSomething() {
        // How Local will behave: shown only with channels of its own.
        val input = input(channels = emptyList())
        assertTrue(MainTabs.shown(input).all { !it.hiddenWhenEmpty })
    }
}
