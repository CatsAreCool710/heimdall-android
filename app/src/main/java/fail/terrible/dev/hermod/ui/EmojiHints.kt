/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
* Copyright 2026 Jeremiah Ticket and the Hermod contributors
*
* Copied from Heidrun for Hermod: the emoji hints of its message field (ChatRows.kt and
* ChatCommandHints.kt), gathered in one file; see the commit history for other changes.
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package fail.terrible.dev.hermod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fail.terrible.dev.hermod.ui.kit.focusHighlight

/** How many emoji the hints offer at most. */
private const val EMOJI_HINTS_MAX = 12

/**
 * The word being typed after a : at the end of [text], for the emoji hints, as in ":thumbs": null
 * unless the : starts the text or follows a space, so a time (12:30), a link (https://) or a
 * name: isn't taken for one, and unless two letters or more follow it, so :D and :P stay smileys.
 */
internal fun emojiQuery(text: String): String? {
    val colon = text.lastIndexOf(':')
    if (colon < 0 || (colon > 0 && !text[colon - 1].isWhitespace())) return null
    val token = text.substring(colon + 1)
    return token.takeIf { t -> t.length >= 2 && t.all { it.isLetterOrDigit() || it == '_' || it == '-' } }
}

/** The name in a ":name:" just closed at the end of [text], as "thumbs_up" in "nice :thumbs_up:", else null. */
internal fun closedEmojiName(text: String): String? =
    text.takeIf { it.endsWith(':') }?.let { emojiQuery(it.dropLast(1)) }

/** The emoji [EmojiHints] suggests for ":[query]", in skin tone [tone], each once. */
internal fun emojiMatches(query: String, data: EmojiData, tone: Int): List<String> =
    data.suggest(query).take(EMOJI_HINTS_MAX).map { data.toned(it, tone) }.distinct()

/** Says a row of suggestions is a list of [count], so each is read as "1 of [count]" and so on. */
private fun Modifier.suggestionList(count: Int): Modifier =
    semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = count) }

/** The [index]th of a [suggestionList]. */
private fun Modifier.suggestionItem(index: Int): Modifier =
    semantics { collectionItemInfo = CollectionItemInfo(rowIndex = 0, rowSpan = 1, columnIndex = index, columnSpan = 1) }

/** Emoji hints, for a ":" and a word at the end of the message, as in ":thumbs". */
@Composable
internal fun EmojiHints(query: String, data: EmojiData, tone: Int, selected: Int = -1, onPick: (String) -> Unit) {
    val matches = remember(query, data, tone) { emojiMatches(query, data, tone) }
    AnimatedVisibility(
        visible = matches.isNotEmpty(),
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit  = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
    ) {
        Surface(
            tonalElevation = 6.dp,
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().suggestionList(matches.size),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Each is read by the screen reader's own name for it.
                itemsIndexed(matches, key = { _, it -> it }) { i, e ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (i == selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .suggestionItem(i)
                            .minimumInteractiveComponentSize()
                            .focusHighlight(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) { onPick(e) }
                    ) {
                        Text(e, fontSize = 22.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        }
    }
}
