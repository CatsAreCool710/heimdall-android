// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    private val none = SetupFacts(notifications = false, microphone = false, nearbyDevices = false, battery = false, push = false)

    @Test
    fun everyStepIsShownInOrderOnAFreshInstall() {
        assertEquals(SetupItem.entries.toList(), setupSteps(none, emptySet()))
    }

    @Test
    fun stepsAlreadyAllowedAreNotShown() {
        val some = none.copy(notifications = true, battery = true)
        assertEquals(listOf(SetupItem.MICROPHONE, SetupItem.NEARBY_DEVICES, SetupItem.PUSH), setupSteps(some, emptySet()))
    }

    @Test
    fun stepsPassedAreNeverShownAgainEvenIfStillMissing() {
        val seen = setOf(SetupItem.NOTIFICATIONS.name, SetupItem.PUSH.name)
        assertEquals(listOf(SetupItem.MICROPHONE, SetupItem.NEARBY_DEVICES, SetupItem.BATTERY), setupSteps(none, seen))
    }

    @Test
    fun theSetupIsFinishedOnlyWhenEveryStepWasPassed() {
        assertTrue(setupUnfinished(emptySet()))
        assertTrue(setupUnfinished(SetupItem.entries.drop(1).map { it.name }.toSet()))
        assertFalse(setupUnfinished(SetupItem.entries.map { it.name }.toSet()))
    }

    @Test
    fun hasNamesEachFact() {
        val all = SetupFacts(notifications = true, microphone = true, nearbyDevices = true, battery = true, push = true)
        SetupItem.entries.forEach { item ->
            assertTrue(all.has(item))
            assertFalse(none.has(item))
        }
        assertEquals(emptyList<SetupItem>(), setupSteps(all, emptySet()))
    }
}
