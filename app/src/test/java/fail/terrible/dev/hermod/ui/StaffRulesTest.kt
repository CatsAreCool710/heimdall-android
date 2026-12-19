// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.engine.reaches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffRulesTest {
    @Test
    fun privateHandoverGoesThroughAnOfferAndOnlyLocalPublicStaffCanBecomeCoOwners() {
        fun highest(privateChannel: Boolean, address: String, role: Role? = null) =
            staffCeiling(Role.OWNER, role, privateChannel, "example.org", address)
        assertEquals(null, highest(true, "ana@example.org", Role.OWNER))
        assertEquals(Role.ADMIN, highest(true, "sam@example.org"))
        assertEquals(Role.ADMIN, highest(false, "sam@example.net"))
        assertEquals(Role.OWNER, highest(false, "sam@example.org"))
        assertEquals(Role.OWNER, highest(false, "sam"))
    }

    @Test
    fun equalsMayActButNotOnThoseAbove() {
        assertTrue(reaches(Role.OWNER, Role.OWNER))
        assertTrue(reaches(Role.ADMIN, Role.ADMIN))
        assertFalse(reaches(Role.ADMIN, Role.OWNER))
        assertFalse(reaches(null, Role.MODERATOR))
    }

    @Test
    fun levelsChangeAsTheDesktopsMayChange() {
        assertTrue(mayChangeLevel(Role.OWNER, Role.OWNER))
        assertTrue(mayChangeLevel(Role.ADMIN, Role.MODERATOR))
        assertTrue(mayChangeLevel(Role.ADMIN, null))
        assertFalse(mayChangeLevel(Role.ADMIN, Role.ADMIN))
        assertFalse(mayChangeLevel(Role.MODERATOR, null))
    }
}
