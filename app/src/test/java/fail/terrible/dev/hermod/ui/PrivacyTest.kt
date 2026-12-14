// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PrivacyTest {
    @Test
    fun aServerIsAnAtSignOrADomainAlone() {
        assertEquals(null to "example.net", blockedOf(" @example.net "))
        assertEquals(null to "example.net", blockedOf("example.net"))
        assertEquals("kim@example.net" to null, blockedOf("kim@example.net"))
        // A bare name is a person on this server.
        assertEquals("kim" to null, blockedOf("kim"))
    }
}
