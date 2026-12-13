// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The engine's events, as heimdall-core writes them for the control socket. */
class EngineEventTest {
    @Test
    fun readsEventsWithoutFields() {
        assertEquals(EngineEvent.Reconnecting, EngineEvent.parse("\"Reconnecting\""))
        assertEquals(EngineEvent.Other("Linked2"), EngineEvent.parse("\"Linked2\""))
    }

    @Test
    fun readsTheLists() {
        val json = """{"Lists":{"channels":[{"name":"Lobby","online":1,"can_hear":3,"private":true,"volume":150}],""" +
            """"contacts":[{"name":"kim","address":"kim@example.org","display_name":"Kim","online":true,"mutual":true,""" +
            """"status":{"availability":"away","message":"driving"},"verified":true,"can_hear":true}]}}"""
        val lists = EngineEvent.parse(json) as EngineEvent.Lists
        val lobby = lists.channels.single()
        assertEquals(Channel(name = "Lobby", online = 1, canHear = 3, private = true, volume = 150), lobby)
        val kim = lists.contacts.single()
        assertEquals(Availability.AWAY, kim.status.availability)
        assertEquals("Kim", kim.displayName)
        assertTrue(kim.verified)
    }

    @Test
    fun readsMissedTurnsAndTheEnd() {
        val missed = EngineEvent.parse("""{"Missed":[[{"kind":"channel","name":"Lobby"},2]]}""") as EngineEvent.Missed
        assertEquals(mapOf(Target(Target.Kind.CHANNEL, "Lobby") to 2), missed.counts)
        assertEquals(EngineEvent.LoginRefused("Invalid"), EngineEvent.parse("""{"LoginRefused":"Invalid"}"""))
        assertEquals(EngineEvent.Closed("Logged out."), EngineEvent.parse("""{"Closed":"Logged out."}"""))
        assertEquals(EngineEvent.NeedsLink("ABCD-1234"), EngineEvent.parse("""{"NeedsLink":{"code":"ABCD-1234"}}"""))
        assertEquals(
            EngineEvent.SecondFactorNeeded(totp = true, problem = null),
            EngineEvent.parse("""{"SecondFactorNeeded":{"totp":true,"problem":null}}"""),
        )
    }

    @Test
    fun targetsAreWrittenAsCommandsTakeThem() {
        assertEquals("""{"kind":"contact","name":"kim"}""", Target(Target.Kind.CONTACT, "kim").toJson())
    }

    @Test
    fun talkingAndTheChosenConversationAreRead() {
        val lobby = Target(Target.Kind.CHANNEL, "Lobby")
        assertEquals(
            EngineEvent.Talking(true, lobby),
            EngineEvent.parse("""{"Talking":{"on":true,"to":{"kind":"channel","name":"Lobby"},"scripted":false}}"""),
        )
        assertEquals(EngineEvent.Talking(false, null), EngineEvent.parse("""{"Talking":{"on":false,"to":null,"scripted":false}}"""))
        assertEquals(
            EngineEvent.TalkTargets(lobby, null),
            EngineEvent.parse("""{"TalkTargets":{"mode":"Selected","selected":{"kind":"channel","name":"Lobby"},"last_heard":null}}"""),
        )
    }

    @Test
    fun theSortOrderIsRead() {
        assertEquals(
            EngineEvent.Sort(SortOrder.NAME, SortOrder.ONLINE_FIRST),
            EngineEvent.parse("""{"Sort":{"account":"name","here":"online_first"}}"""),
        )
        assertEquals(EngineEvent.Sort(SortOrder.RECENT, null), EngineEvent.parse("""{"Sort":{"account":"recent","here":null}}"""))
        assertEquals("\"online_first\"", SortOrder.ONLINE_FIRST.toJson())
    }

    @Test
    fun readsStaffRolesReportsAndChannels() {
        val connected = EngineEvent.parse(
            """{"Connected":{"name":"kim","address":"kim@example.org","server":"wss://example.org","role":"moderator","quic":true}}""",
        ) as EngineEvent.Connected
        assertEquals(Role.MODERATOR, connected.role)
        assertEquals(EngineEvent.AdminChanged(null), EngineEvent.parse("""{"AdminChanged":{}}"""))
        val lists = EngineEvent.parse("""{"Lists":{"channels":[{"name":"Lobby","level":"admin"},{"name":"Team"}],"contacts":[]}}""") as EngineEvent.Lists
        assertEquals(listOf(Role.ADMIN, null), lists.channels.map { it.level })
        val admin = (EngineEvent.parse(
            """{"Admin":{"pending":[],"accounts":[{"name":"sam","role":"owner","disabled":false}],"bots":[],""" +
                """"settings":{"signups":"closed","talk_seconds":60,"history":{"text_days":0,"text_count":0,"voice_hours":0,"voice_count":0},""" +
                """"invites":{"members":false,"days":7,"per_member":0},"announcement_days":7,""" +
                """"channels":{"public":"staff","private":"nobody","per_account":3,"members":0,"auto_join":["Lobby"]}},""" +
                """"reports":[{"id":4,"from":"kim@example.org","about":"lee@example.org","channel":"Lobby","reason":"spam","quoted":"Lee, 14:02: buy","at":5}],""" +
                """"blocked_names":["admins"]}}""",
        ) as EngineEvent.Admin).state
        assertEquals(Role.OWNER, admin.accounts.single().role)
        assertEquals(ChannelRules(ChannelMakers.STAFF, ChannelMakers.NOBODY, 3, 0, listOf("Lobby")), admin.settings.channels)
        assertEquals("Lee, 14:02: buy", admin.reports.single().quoted)
        assertEquals(listOf("admins"), admin.blockedNames)
        val channels = EngineEvent.parse(
            """{"ServerChannels":[{"room":"r1","name":"Lobby","created_at":1,"owners":["sam@example.org"],"members":4,"online":1},""" +
                """{"room":"r2","created_at":2,"members":2,"online":0,"removed":["lee@example.org"]}]}""",
        ) as EngineEvent.ServerChannels
        assertEquals(listOf("Lobby", null), channels.channels.map { it.name })
        assertEquals(listOf("lee@example.org"), channels.channels[1].removed)
        val staff = EngineEvent.parse(
            """{"ChannelStaff":{"channel":"Lobby","staff":[{"address":"sam@example.org","name":"Sam","level":"owner"}],"summary":"Owners: Sam."}}""",
        ) as EngineEvent.ChannelStaff
        assertEquals(StaffMember("sam@example.org", "Sam", Role.OWNER), staff.staff.single())
        assertTrue(Role.ADMIN.reaches(Role.MODERATOR) && !Role.MODERATOR.reaches(Role.ADMIN))
    }
}
