// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A sound's vibration follows the engine's pulses. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class HapticPatternsTest {
    private val p = HapticPrimitives()

    private fun kinds(vararg pulses: Pair<Int, Felt>) =
        patternFromFeel(pulses.toList(), 1f, p)!!.map { it.primitive }

    @Test
    fun eachFeelHasItsOwnTexture() {
        // Never a click, which is too brief to feel and is what TalkBack taps with.
        assertEquals(
            listOf(p.thud, p.rise, p.fall, p.spin),
            kinds(0 to Felt.THUD, 60 to Felt.RISE, 120 to Felt.FALL, 180 to Felt.SPIN),
        )
        assertEquals(listOf(p.slowRise), kinds(0 to Felt.SLOW_RISE))
    }

    @Test
    fun pausesFollowThePulses() {
        // Two thuds 260 ms apart: a 90 ms thud, then 170 ms still.
        val busy = patternFromFeel(listOf(0 to Felt.THUD, 260 to Felt.THUD), 1f, p)!!
        assertEquals(170L, busy[0].gapAfter)
        assertEquals(0L, busy[1].gapAfter)
        // Pulses close together still get a pause that can be felt.
        val close = patternFromFeel(listOf(0 to Felt.THUD, 50 to Felt.RISE), 1f, p)!!
        assertEquals(40L, close[0].gapAfter)
    }

    @Test
    fun atMostFourPulses() {
        assertEquals(4, kinds(*Array(6) { it * 100 to Felt.THUD }).size)
    }

    @Test
    fun noPulsesHasNoVibration() {
        assertNull(patternFromFeel(emptyList(), 1f, p))
    }
}
