// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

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
    fun linesReadAsOnTheDesktop() {
        val now = System.currentTimeMillis()
        val at = now / 1000
        val time = HistoryLines.whenSaid(at, now)
        val text = HistoryItem(1, at, "kim@example.org", "Kim", false, HistoryItem.Kind.Text("on my way"),
            HistoryItem.Reply.Known(5, "Sam", false, "where are you"))
        assertEquals("Kim, $time, replying to Sam, \"where are you\": on my way", HistoryLines.line(text, now))
        val voice = text.copy(kind = HistoryItem.Kind.Voice(1000, heard = false, downloaded = false), reply = null)
        assertEquals("Kim, $time, voice, 1 second, missed, not downloaded", HistoryLines.line(voice, now))
    }

    @Test
    fun reactionsAreReadAsOnTheDesktop() {
        val json = """{"Item":{"conversation":{"kind":"channel","name":"Lobby"},"item":{"id":7,"at":1765400000,""" +
            """"from":"kim@example.org","name":"Kim","own":false,"kind":{"Text":{"text":"on my way"}},"reactions":[""" +
            """{"from":"sam@example.org","name":"Sam","own":false,"emoji":"\uD83D\uDC4D"},""" +
            """{"from":"me@example.org","name":"you","own":true,"emoji":"\uD83D\uDC4D"},""" +
            """{"from":"lee@example.org","name":"Lee","own":false,"emoji":"ok"}]},"live":false}}"""
        val item = (EngineEvent.parse(json) as EngineEvent.Item).item
        assertEquals("Reactions: \uD83D\uDC4D from Sam and you; ok from Lee", HistoryLines.reactionsWords(item))
        assertTrue(HistoryLines.line(item).endsWith("on my way. Reactions: \uD83D\uDC4D from Sam and you; ok from Lee"))
        assertTrue(item.ownReaction("\uD83D\uDC4D"))
        assertEquals(null, HistoryLines.reactionsWords(item.copy(reactions = emptyList())))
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
