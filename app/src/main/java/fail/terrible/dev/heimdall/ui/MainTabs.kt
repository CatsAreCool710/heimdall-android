// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import fail.terrible.dev.heimdall.engine.Channel
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.engine.Role
import fail.terrible.dev.heimdall.engine.Target

/**
 * The main screen's tabs, in order. A channel tab shows the channels its [channels] takes, so
 * Channels can later become several tabs (private, public, local) by giving each its own test;
 * a tab that [hiddenWhenEmpty] is left out while it has nothing.
 */
enum class MainTab(
    val channels: ((Channel) -> Boolean)? = null,
    val hiddenWhenEmpty: Boolean = false,
) {
    CONTACTS,
    CHANNELS(channels = { true }),
    REQUESTS,
    ;

    val showsChannels get() = channels != null
}

/** What the tabs are built from, so the rules can be tested without the engine. */
data class TabsInput(
    val channels: List<Channel>,
    val contactTargets: List<Target>,
    val missed: Map<Target, Int>,
    val unread: Map<Target, Int>,
    val waitingRequests: Int,
) {
    companion object {
        fun of(state: ConnectionState) = TabsInput(
            channels = state.channels,
            contactTargets = state.contacts.map { it.target },
            missed = state.missed,
            unread = state.unread,
            waitingRequests = state.invitations.size + state.contactRequests.size,
        )
    }
}

object MainTabs {
    /** The tabs shown, in order. */
    fun shown(input: TabsInput): List<MainTab> =
        MainTab.entries.filter { !it.hiddenWhenEmpty || has(it, input) }

    /** The channels on [tab], in the engine's order; none on a tab that isn't a channel tab. */
    fun channelsOn(tab: MainTab, channels: List<Channel>): List<Channel> =
        tab.channels?.let { take -> channels.filter(take) } ?: emptyList()

    /**
     * The tab's badge: on a conversation tab, how many of its conversations have missed voice or
     * unread messages; on Requests, the invitations and contact requests waiting.
     */
    fun newCount(tab: MainTab, input: TabsInput): Int {
        fun new(t: Target) = (input.missed[t] ?: 0) > 0 || (input.unread[t] ?: 0) > 0
        return when {
            tab == MainTab.REQUESTS -> input.waitingRequests
            tab == MainTab.CONTACTS -> input.contactTargets.count(::new)
            else -> channelsOn(tab, input.channels).count { new(it.target) }
        }
    }

    /** The tab [target] is listed on, among [shown]; null when it's on none of them. */
    fun tabOf(target: Target, input: TabsInput, shown: List<MainTab>): MainTab? = shown.firstOrNull { tab ->
        when {
            tab == MainTab.CONTACTS -> target in input.contactTargets
            tab.showsChannels -> channelsOn(tab, input.channels).any { it.target == target }
            else -> false
        }
    }

    private fun has(tab: MainTab, input: TabsInput) = when {
        tab == MainTab.CONTACTS -> input.contactTargets.isNotEmpty()
        tab.showsChannels -> channelsOn(tab, input.channels).isNotEmpty()
        else -> input.waitingRequests > 0
    }

    /** More options on [tab], in order, for someone with server [role] (null for none). */
    fun menu(tab: MainTab, role: Role?, mayReports: Boolean, maySettings: Boolean): List<MenuItem> = buildList {
        add(MenuItem.CREATE_CHANNEL)
        add(MenuItem.FIND_CHANNEL)
        add(MenuItem.ADD_CONTACT)
        if (tab.showsChannels || tab == MainTab.REQUESTS) add(MenuItem.JOIN_LINK)
        if (tab.showsChannels || tab == MainTab.CONTACTS) add(MenuItem.SORT)
        add(MenuItem.STATUS)
        add(MenuItem.DEAFEN)
        add(MenuItem.VOICE_ACTIVITY)
        add(MenuItem.MESSAGE_OF_THE_DAY)
        if (role != null) {
            if (mayReports) add(MenuItem.REPORTS)
            if (maySettings) add(MenuItem.SERVER_SETTINGS)
            add(MenuItem.SERVER_STAFF)
        }
        add(MenuItem.SETTINGS)
        add(MenuItem.HELP)
        add(MenuItem.ABOUT)
        add(MenuItem.EXIT)
    }
}

/** An item of More options. */
enum class MenuItem {
    CREATE_CHANNEL, FIND_CHANNEL, ADD_CONTACT, JOIN_LINK, SORT, STATUS, DEAFEN, VOICE_ACTIVITY,
    MESSAGE_OF_THE_DAY, REPORTS, SERVER_SETTINGS, SERVER_STAFF, SETTINGS, HELP, ABOUT, EXIT,
}
