// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTest {
    private val lobby = Target(Target.Kind.CHANNEL, "Lobby")

    @Test
    fun readsItemsAsTheEngineSendsThem() {
        val json = """{"Item":{"conversation":{"kind":"channel","name":"Lobby"},"item":{"id":7,"room":"r","seq":3,"uid":"u",""" +
            """"at":1765400000,"from":"kim@example.org","name":"Kim","own":false,"kind":{"Text":{"text":"on my way"}},""" +
            """"reply":{"uid":"x","original":{"Known":{"id":5,"from":"sam@example.org","name":"Sam","own":false,"excerpt":"where are you"}}}},""" +
            """"live":true}}"""
        val event = EngineEvent.parse(json) as EngineEvent.Item
        assertEquals(lobby, event.conversation)
        assertTrue(event.live)
        assertEquals(HistoryItem.Kind.Text("on my way"), event.item.kind)
        assertEquals(HistoryItem.Reply.Known(5, "Sam", false, "where are you"), event.item.reply)
        val voice = EngineEvent.parse(
            """{"History":{"conversation":{"kind":"channel","name":"Lobby"},"items":[{"id":8,"at":1765400000,"from":"me@example.org",""" +
                """"name":"You","own":true,"kind":{"Voice":{"millis":8200,"heard":false,"downloaded":true}},"reply":null}]}}""",
        ) as EngineEvent.History
        assertEquals(HistoryItem.Kind.Voice(8200, heard = false, downloaded = true), voice.items.single().kind)
        assertEquals(EngineEvent.ItemRemoved(lobby, 8), EngineEvent.parse("""{"ItemRemoved":{"conversation":{"kind":"channel","name":"Lobby"},"id":8}}"""))
    }

    @Test
    fun theEnginesWordsAreKept() {
        val json = """{"Item":{"conversation":{"kind":"channel","name":"Lobby"},"item":{"id":7,"at":1765400000,""" +
            """"from":"kim@example.org","name":"Kim","own":false,"kind":{"Text":{"text":"on my way"}},""" +
            """"reactions":[{"from":"sam@example.org","name":"Sam","own":true,"emoji":"ok"}],""" +
            """"line":"Kim, 14:02: on my way","excerpt":"on my way","announcement":"Kim in Lobby: on my way"},"live":true}}"""
        val item = (EngineEvent.parse(json) as EngineEvent.Item).item
        assertEquals("Kim, 14:02: on my way", item.line)
        assertEquals("on my way", item.excerpt)
        assertEquals("Kim in Lobby: on my way", item.announcement)
        assertTrue(item.ownReaction("ok"))
        // The item's own JSON is kept, for the engine to word it again later.
        assertTrue(item.json.contains("\"line\":\"Kim, 14:02: on my way\""))
        val voice = (EngineEvent.parse(
            """{"History":{"conversation":{"kind":"channel","name":"Lobby"},"items":[{"id":8,"at":1,""" +
                """"kind":{"Voice":{"millis":1000}},"line":"You, 14:02, voice, 1 second"}]}}""",
        ) as EngineEvent.History).items.single()
        assertEquals(null, voice.announcement)
        assertTrue(voice.json.isNotEmpty())
    }

    @Test
    fun itemsArePlacedAsTheEngineDoes() {
        val a = HistoryItem(5, 0, "", "Kim", false, HistoryItem.Kind.Text("a"))
        val b = a.copy(id = 6)
        assertEquals(listOf(a, b), place(listOf(a), b))
        assertEquals(listOf(a.copy(name = "Sam")), place(listOf(a), a.copy(name = "Sam")))
        assertEquals(listOf(b), place(listOf(b), a))
    }

    @Test
    fun aDeletedOriginalAndUnknownVariantsStillRead() {
        val item = HistoryItem.parse(
            EngineEvent.json.parseToJsonElement(
                """{"id":2,"at":1,"kind":{"Sticker":{"pack":"x"}},"reply":{"original":"Deleted"}}""",
            ),
        )
        assertEquals(HistoryItem.Kind.Text(""), item.kind)
        assertEquals(HistoryItem.Reply.Deleted, item.reply)
        val other = HistoryItem.parse(
            EngineEvent.json.parseToJsonElement("""{"id":3,"at":1,"kind":{"Text":{"text":"hi"}},"reply":{"original":"Gone"}}"""),
        )
        assertEquals(HistoryItem.Reply.Unknown, other.reply)
    }
}
