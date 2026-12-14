// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Channel
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChannelWordsTest {
    @Test
    fun peopleOnAnotherServerAreNamedWithIt() {
        assertEquals("Kim (example.net)", ChannelWords.person("Kim", "kim@example.net", "example.org"))
        assertEquals("Kim", ChannelWords.person("Kim", "kim@example.org", "example.org"))
        assertEquals("kim@example.net", ChannelWords.person(null, "kim@example.net", "example.org"))
        assertEquals("kim", ChannelWords.person(null, "kim@example.org", "example.org"))
        // Server names are not told apart by case.
        assertEquals("Kim", ChannelWords.person("Kim", "kim@Example.org", "example.org"))
    }

    @Test
    fun theEngineGetsWhatItsWordingReads() {
        val json = Json.parseToJsonElement(
            ChannelWords.spokenJson(Channel("test", private = true, local = true, on = "example.org", makerName = "Kim", nickname = "Friends")),
        ).jsonObject
        assertEquals("test", json.getValue("name").jsonPrimitive.content)
        assertEquals(true, json.getValue("private").jsonPrimitive.boolean)
        assertEquals(true, json.getValue("local").jsonPrimitive.boolean)
        assertEquals("example.org", json.getValue("on").jsonPrimitive.content)
        assertEquals("Kim", json.getValue("maker_name").jsonPrimitive.content)
        assertEquals("Friends", json.getValue("nickname").jsonPrimitive.content)
        // Online is required by the engine's type.
        assertEquals(0, json.getValue("online").jsonPrimitive.content.toInt())
        assertFalse("maker" in json)
    }

    @Test
    fun timesSayTheDayOnlyWhenItIsNotToday() {
        val zone = ZoneOffset.UTC
        fun at(day: Int, hour: Int) = LocalDateTime.of(2026, 12, day, hour, 0).toEpochSecond(zone)
        val now = at(14, 9)
        // Newer Java writes a narrow space before AM and PM.
        fun said(at: Long) = ChannelWords.time(at, now, zone, Locale.US).replace('\u202f', ' ')
        assertEquals("6:00 PM", said(at(14, 18)))
        assertEquals("Tue 6:00 PM", said(at(15, 18)))
        assertEquals(true, said(at(30, 18)).startsWith("Dec 30, 2026"))
    }
}
