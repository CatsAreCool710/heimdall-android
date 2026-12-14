// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryHelpTest {
    @Test
    fun aListedMakerGetsItsOwnPage() {
        assertEquals("https://dontkillmyapp.com/samsung", dontKillMyAppUrl("samsung"))
        assertEquals("https://dontkillmyapp.com/oneplus", dontKillMyAppUrl(" OnePlus "))
    }

    @Test
    fun xiaomisOtherNamesGetXiaomisPage() {
        assertEquals("https://dontkillmyapp.com/xiaomi", dontKillMyAppUrl("Redmi"))
        assertEquals("https://dontkillmyapp.com/xiaomi", dontKillMyAppUrl("POCO"))
    }

    @Test
    fun anyOtherMakerGetsTheHomePage() {
        assertEquals("https://dontkillmyapp.com/", dontKillMyAppUrl("example"))
        assertEquals("https://dontkillmyapp.com/", dontKillMyAppUrl(""))
    }
}
