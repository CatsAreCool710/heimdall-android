// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A sound's vibration follows its notes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class HapticPatternsTest {
    private val p = HapticPrimitives()

    private fun kinds(vararg notes: Pair<Float, Int>) =
        patternFromNotes(notes.toList(), 1f, p)!!.map { it.primitive }

    @Test
    fun aRisingPairThudsThenRises() {
        // incoming_start: 880 Hz then 1320 Hz. A tone is a thud, never a click, which is too
        // brief to feel and is what TalkBack taps with.
        assertEquals(listOf(p.thud, p.rise), kinds(880f to 50, 1320f to 70))
        // incoming_end, the same falling.
        assertEquals(listOf(p.thud, p.fall), kinds(1320f to 50, 880f to 70))
        // A single short note, as own_end's, is still felt: a thud.
        assertEquals(listOf(p.thud), kinds(784f to 60))
    }

    @Test
    fun aHeldNoteThudsAndGapsSeparatePulses() {
        // busy: two held notes the same, a gap between.
        val busy = patternFromNotes(listOf(420f to 140, 0f to 80, 420f to 140), 1f, p)!!
        assertEquals(listOf(p.thud, p.thud), busy.map { it.primitive })
        assertEquals(220L - 90L, busy[0].gapAfter)
        assertEquals(0L, busy[1].gapAfter)
    }

    @Test
    fun atMostFourPulses() {
        assertEquals(4, kinds(100f to 50, 200f to 50, 300f to 50, 400f to 50, 500f to 50).size)
    }

    @Test
    fun silenceHasNoVibration() {
        assertNull(patternFromNotes(listOf(0f to 100), 1f, p))
    }
}
