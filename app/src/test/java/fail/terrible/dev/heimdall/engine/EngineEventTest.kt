// SPDX-License-Identifier: AGPL-3.0-only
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
}
