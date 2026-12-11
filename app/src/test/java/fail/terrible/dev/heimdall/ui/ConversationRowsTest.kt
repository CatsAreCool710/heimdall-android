// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import fail.terrible.dev.heimdall.engine.Availability
import fail.terrible.dev.heimdall.engine.Channel
import fail.terrible.dev.heimdall.engine.Contact
import fail.terrible.dev.heimdall.engine.Status
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** List rows say what the desktop app's rows say, in its order. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ConversationRowsTest {
    private val res get() = ApplicationProvider.getApplicationContext<Application>().resources

    @Test
    fun channelRows() {
        assertEquals(
            "channel, 3 can hear, 1 online",
            ConversationRows.channel(res, Channel(name = "Lobby", online = 1, canHear = 3), missed = 0),
        )
        assertEquals(
            "invite-only channel, nobody else can hear, nobody online, muted, volume 150%, 2 missed",
            ConversationRows.channel(res, Channel(name = "Team", private = true, muted = true, volume = 150), missed = 2),
        )
    }

    @Test
    fun contactRows() {
        val kim = Contact(
            name = "kim",
            address = "kim@example.org",
            displayName = "Kim",
            online = true,
            mutual = true,
            status = Status(Availability.BUSY, "driving"),
            verified = true,
        )
        assertEquals("Kim", ConversationRows.contactName(kim))
        assertEquals("kim@example.org, online, busy, driving, verified", ConversationRows.contact(res, kim, missed = 0))
        assertEquals("has not added you back", ConversationRows.contact(res, Contact(name = "lee"), missed = 0))
        assertEquals("test contact, plays back what you say, 1 missed", ConversationRows.contact(res, Contact(name = "Echo"), missed = 1))
    }
}
