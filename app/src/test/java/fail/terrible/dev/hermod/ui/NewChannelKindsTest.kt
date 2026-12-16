// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.ChannelKind
import org.junit.Assert.assertEquals
import org.junit.Test

class NewChannelKindsTest {
    @Test
    fun aChannelTabOffersItsOwnKindAlone() {
        for (kind in ChannelKind.entries) {
            assertEquals(listOf(kind), NewChannelKinds.offered(kind, publicAllowed = true, localAccount = false))
        }
        assertEquals(ChannelKind.entries, NewChannelKinds.offered(null, publicAllowed = true, localAccount = false))
    }

    @Test
    fun publicAndLocalOnlyForThoseWhoMayCreateThem() {
        assertEquals(emptyList<ChannelKind>(), NewChannelKinds.offered(ChannelKind.PUBLIC, publicAllowed = false, localAccount = false))
        assertEquals(emptyList<ChannelKind>(), NewChannelKinds.offered(ChannelKind.LOCAL, publicAllowed = false, localAccount = false))
        assertEquals(listOf(ChannelKind.PRIVATE), NewChannelKinds.offered(ChannelKind.PRIVATE, publicAllowed = false, localAccount = false))
        assertEquals(listOf(ChannelKind.PRIVATE), NewChannelKinds.offered(null, publicAllowed = false, localAccount = false))
    }

    @Test
    fun anAccountLocalToItsServerIsNotOfferedPublic() {
        assertEquals(listOf(ChannelKind.PRIVATE, ChannelKind.LOCAL), NewChannelKinds.offered(null, publicAllowed = true, localAccount = true))
        assertEquals(emptyList<ChannelKind>(), NewChannelKinds.offered(ChannelKind.PUBLIC, publicAllowed = true, localAccount = true))
    }

    @Test
    fun eachKindIsSentAsTheEngineTakesIt() {
        assertEquals(true to false, NewChannelKinds.sent(ChannelKind.PRIVATE, privateFromOtherServers = false))
        assertEquals(true to true, NewChannelKinds.sent(ChannelKind.PRIVATE, privateFromOtherServers = true))
        assertEquals(false to true, NewChannelKinds.sent(ChannelKind.PUBLIC, privateFromOtherServers = true))
        assertEquals(false to false, NewChannelKinds.sent(ChannelKind.LOCAL, privateFromOtherServers = true))
    }

    @Test
    fun capsAndPoolsAsAServerStarts() {
        assertEquals(100, NewChannelKinds.membersAtStart(ChannelKind.PRIVATE))
        assertEquals(1000, NewChannelKinds.membersAtStart(ChannelKind.LOCAL))
        assertEquals("public", NewChannelKinds.pool(ChannelKind.LOCAL))
        assertEquals("private", NewChannelKinds.pool(ChannelKind.PRIVATE))
    }
}
