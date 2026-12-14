// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinRulesTest {
    @Test
    fun linksStartAtSevenDaysAndTwentyFivePeople() {
        assertEquals(
            """{"expires_in":604800,"uses":25,"label":null}""",
            LinkTerms().toJson().toString(),
        )
        // A contact link: 7 days, 1 person.
        assertEquals(1, LinkTerms.CONTACT.uses)
        assertEquals(604_800, LinkTerms.CONTACT.expiresIn)
    }

    @Test
    fun noEndAnyNumberAGuestAndListenOnlyAreSent() {
        val json = LinkTerms(expiresIn = null, uses = null, label = "  Choir ", guest = LinkTerms.guestDays(3), listener = true).toJson().toString()
        assertEquals("""{"expires_in":null,"uses":null,"label":"Choir","guest":259200,"listener":true}""", json)
        assertFalse("guest" in LinkTerms(label = " ").toJson())
        assertEquals("""{"expires_in":604800,"uses":25,"label":null}""", LinkTerms(label = " ").toJson().toString())
    }

    @Test
    fun aLabelIsCheckedAsTheProtocolChecksIt() {
        assertTrue(LinkTerms(label = null).labelOk)
        assertTrue(LinkTerms(label = "  " + "x".repeat(64) + " ").labelOk)
        assertFalse(LinkTerms(label = "x".repeat(65)).labelOk)
        assertFalse(LinkTerms(label = "two\nlines").labelOk)
        // Characters, not UTF-16 units: 64 emoji fit.
        assertTrue(LinkTerms(label = "\uD83D\uDE00".repeat(64)).labelOk)
    }

    @Test
    fun guestPassesLastOneToThirtyDays() {
        assertEquals(LinkTerms.DAY, LinkTerms.guestDays(0))
        assertEquals(30 * LinkTerms.DAY, LinkTerms.guestDays(90))
        assertEquals(listOf(null, 3600, 86_400, 604_800), LinkTerms.GUEST)
    }

    @Test
    fun channelAndContactLinksAreAskedAboutFirst() {
        assertTrue(JoinRules.asksFirst(" hermod://channel/example.org/Den#k.t"))
        assertTrue(JoinRules.asksFirst("hermod://local-channel/example.org/Den#k.t"))
        assertTrue(JoinRules.asksFirst("hermod://contact/example.org/kim#t"))
        // An invitation to a server, or text that is no link, joins as before.
        assertFalse(JoinRules.asksFirst("hermod://invite/example.org/abc"))
        assertFalse(JoinRules.asksFirst("hermod://channelx/a"))
        assertFalse(JoinRules.asksFirst("Den"))
    }

    @Test
    fun publicListChoicesAreTheDesktops() {
        val lobby = Listed("Lobby", inviteOnly = false, requests = false)
        val choir = Listed("Choir", inviteOnly = true, requests = true)
        val den = Listed("Den", inviteOnly = true, requests = false)
        assertEquals(ListChoice.Join("Lobby"), JoinRules.choose(false, lobby, null))
        assertEquals(ListChoice.Join("#Lobby@example.net"), JoinRules.choose(false, lobby, "example.net"))
        assertEquals(ListChoice.Why.JOIN_INSTEAD, JoinRules.choose(true, lobby, null))
        assertEquals(ListChoice.Ask("#Choir@example.net"), JoinRules.choose(true, choir, "example.net"))
        assertEquals(ListChoice.Why.ASK_INSTEAD, JoinRules.choose(false, choir, null))
        assertEquals(ListChoice.Why.NO_REQUESTS, JoinRules.choose(true, den, null))
        assertEquals(ListChoice.Why.NO_REQUESTS, JoinRules.choose(false, den, null))
    }
}
