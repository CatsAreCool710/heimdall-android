// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListenRulesTest {
    @Test
    fun actsAreSentAsTheEngineReadsThem() {
        assertEquals("""{"mode":"scan"}""", ListenRules.mode(ListenMode.SCAN).toString())
        assertEquals("""{"talk_back":true}""", ListenRules.talkBack(true).toString())
        assertEquals("""{"hold":30}""", ListenRules.holdAct(99).toString())
        assertEquals("""{"hold":0}""", ListenRules.holdAct(-1).toString())
        assertEquals("""{"priority":null}""", ListenRules.priority(null).toString())
        assertEquals("""{"announce":"sound"}""", ListenRules.announce(SwitchAnnounce.SOUND).toString())
    }

    @Test
    fun scanSettingsGoInOneGo() {
        val s = ScanSettings().toggle("Den", true).toggle("&Lobby", true).prioritize("Den")
        assertEquals(
            """{"scan":{"channels":["Den","&Lobby"],"priority":"Den","hold":4,"announce":"speech"}}""",
            s.toJson().toString(),
        )
        assertEquals("""{"scan":{"channels":[],"hold":4,"announce":"speech"}}""", ScanSettings().toJson().toString())
    }

    @Test
    fun aPriorityChannelIsOnTheListAndLeavesWithIt() {
        val s = ScanSettings().prioritize("Den")
        assertEquals(listOf("Den"), s.channels)
        val off = s.toggle("Den", false)
        assertEquals(emptyList<String>(), off.channels)
        assertNull(off.priority)
        assertEquals(s, s.toggle("Den", true))
    }

    @Test
    fun unknownWordsReadAsTheDefaults() {
        assertEquals(ListenMode.ONE, ListenRules.modeOf("one"))
        assertEquals(ListenMode.ALL, ListenRules.modeOf("later"))
        assertEquals(SwitchAnnounce.SPEECH, ListenRules.announceOf("later"))
    }
}
