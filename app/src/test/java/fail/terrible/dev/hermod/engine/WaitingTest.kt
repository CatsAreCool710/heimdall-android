package fail.terrible.dev.hermod.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaitingTest {
    private val lobby = Target(Target.Kind.CHANNEL, "Lobby")
    private val sam = Target(Target.Kind.CONTACT, "Sam")

    @Test
    fun voiceAndMessagesCountTogether() {
        assertEquals(0, Waiting.total(emptyMap(), emptyMap()))
        assertEquals(5, Waiting.total(mapOf(lobby to 2), mapOf(lobby to 1, sam to 2)))
    }

    @Test
    fun notificationsGoOnlyWhenNothingWaitsAnyMore() {
        // Read on the laptop: the phone's last count goes to nothing.
        assertTrue(Waiting.cleared(before = 3, after = 0))
        // Some still waits: the notifications stay.
        assertFalse(Waiting.cleared(before = 3, after = 1))
        // Nothing waited: a notification for a nudge or a request is not taken away.
        assertFalse(Waiting.cleared(before = 0, after = 0))
        // More came.
        assertFalse(Waiting.cleared(before = 0, after = 2))
    }
}
