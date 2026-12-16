/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
* Copyright 2026 Jeremiah Ticket and the Hermod contributors
*
* Copied from Heidrun for Hermod: its reactions (ReactionRow and ReactionDetailsSheet from
* ChatMessageItem.kt, CustomReactionDialog.kt, and the quick reactions of MessageActionsSheet.kt),
* for Hermod's history items, whose reactions come from the engine with each reacter's name
* and whether it's this account; see the commit history for other changes.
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

import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.HistoryItem
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.copyText
import fail.terrible.dev.hermod.ui.kit.focusHighlight

/** The quick reactions, as Heidrun offers them. */
private val QUICK_REACTIONS = listOf("👍", "👎", "❤️", "😂", "😮", "🎉")

/** The most a typed reaction holds. */
private const val REACTION_MAX = 32

/** One reaction on an item: what, and who, each by name and whether it's this account. */
internal class ReactionGroup(val text: String, val people: List<HistoryItem.Reaction>) {
    val mine get() = people.any { it.own }
}

/**
 * [item]'s reactions, grouped, most first, then by what they are: a stable order, so a chip does
 * not move under the user's finger.
 */
internal fun reactionGroups(item: HistoryItem): List<ReactionGroup> =
    item.reactions.groupBy { it.emoji }
        .map { (text, people) -> ReactionGroup(text, people) }
        .sortedWith(compareByDescending<ReactionGroup> { it.people.size }.thenBy { it.text })

/** Names in a group, this account first, as "you". */
private fun names(people: List<HistoryItem.Reaction>, you: String): String =
    people.sortedBy { !it.own }.joinToString(", ") { if (it.own) you else it.name }

/**
 * An item's actions as a bottom sheet, opened by a long press: the quick reactions with a custom
 * one, then Reply, Play for a turn, who reacted, and Copy. [onReact] gets an emoji or word and
 * whether it is already this account's, to take back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ItemActionsSheet(
    item: HistoryItem,
    line: String,
    onReact: (String, Boolean) -> Unit,
    onCustomReaction: () -> Unit,
    onReply: () -> Unit,
    onPlay: (() -> Unit)?,
    onShowWho: () -> Unit,
    onDismiss: () -> Unit,
    /** Reports who sent it to the server's moderators; null for one's own. */
    onReport: (() -> Unit)? = null,
    /** Marks a voice message heard (true) or not; null for a message. */
    onMarkHeard: ((Boolean) -> Unit)? = null,
    /** Deletes it from this phone. */
    onDeleteHere: (() -> Unit)? = null,
    /** Asks, then deletes it for everyone; null where the engine would not (not one's own, not staff). */
    onDeleteEverywhere: (() -> Unit)? = null,
    /** Makes it, and what came after, wait again on every device; null for one's own. */
    onMarkUnread: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    // Named as a pane, so the screen reader says which sheet opened.
    val sheetTitle = stringResource(R.string.chat_message_actions)
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.semantics { paneTitle = sheetTitle }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            // What's being acted on.
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { contentDescription = line },
            )
            HorizontalDivider()
            // A label for the row, so the emoji are read as reactions to choose from.
            Text(
                stringResource(R.string.chat_react_send),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (emoji in QUICK_REACTIONS) {
                    val mine = item.ownReaction(emoji)
                    val yours = stringResource(R.string.chat_reaction_yours)
                    Text(
                        text = emoji,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier
                            .focusHighlight(RoundedCornerShape(24.dp))
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false, radius = 24.dp),
                            ) {
                                onReact(emoji, mine)
                                onDismiss()
                            }
                            // One already given is said as yours, and the tap takes it back.
                            .then(if (mine) Modifier.semantics { stateDescription = yours } else Modifier)
                            .padding(8.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.chat_react_custom),
                    modifier = Modifier
                        .focusHighlight(RoundedCornerShape(24.dp))
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = false, radius = 24.dp),
                        ) {
                            onCustomReaction()
                            onDismiss()
                        }
                        .padding(12.dp),
                )
            }
            HorizontalDivider()
            ListItem(
                headlineContent = { Text(stringResource(R.string.reply)) },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onReply(); onDismiss() },
            )
            if (onPlay != null) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.play)) },
                    leadingContent = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onPlay(); onDismiss() },
                )
            }
            if (item.reactions.isNotEmpty()) {
                val summary = reactionGroups(item).joinToString("  ") { "${it.text} ${it.people.size}" }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.chat_reactions_who)) },
                    supportingContent = { Text(summary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Filled.EmojiEmotions, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onShowWho(); onDismiss() },
                )
            }
            (item.kind as? HistoryItem.Kind.Text)?.let { text ->
                ListItem(
                    headlineContent = { Text(stringResource(R.string.copy)) },
                    leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) {
                        copyText(ctx, text.text)
                        onDismiss()
                    },
                )
            }
            val voice = item.kind as? HistoryItem.Kind.Voice
            if (voice != null && onMarkHeard != null) {
                ListItem(
                    headlineContent = { Text(stringResource(if (voice.heard) R.string.item_mark_unheard else R.string.item_mark_heard)) },
                    leadingContent = { Icon(if (voice.heard) Icons.Filled.MarkEmailUnread else Icons.Filled.DoneAll, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onMarkHeard(!voice.heard); onDismiss() },
                )
            }
            if (onMarkUnread != null) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.mark_unread_from_here)) },
                    leadingContent = { Icon(Icons.Filled.MarkChatUnread, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onMarkUnread(); onDismiss() },
                )
            }
            if (onReport != null) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.report)) },
                    leadingContent = { Icon(Icons.Filled.Flag, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onReport(); onDismiss() },
                )
            }
            if (onDeleteHere != null) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.item_delete_here)) },
                    leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onDeleteHere(); onDismiss() },
                )
            }
            if (onDeleteEverywhere != null) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.item_delete_everyone)) },
                    leadingContent = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
                    modifier = Modifier.focusHighlight().clickable(role = Role.Button) { onDeleteEverywhere(); onDismiss() },
                )
            }
        }
    }
}

/**
 * The reactions on an item, as chips beneath it. Sized to their content, since a reaction can be
 * a short word as readily as an emoji, and truncated so one cannot take the row. A chip the user
 * is part of is filled and outlined. Tapping toggles their own reaction; a long press shows who
 * reacted. [onAdd] adds another without going through the item's actions.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun ReactionRow(
    groups: List<ReactionGroup>,
    onToggle: (String, Boolean) -> Unit,
    onAdd: () -> Unit,
    onShowWho: (String) -> Unit,
) {
    val whoLabel = stringResource(R.string.chat_reactions_who)
    val you = stringResource(R.string.chat_reaction_you)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (g in groups) {
            val mine = g.mine
            val shape = RoundedCornerShape(10.dp)
            val description = stringResource(R.string.chat_reaction_cd, g.text, names(g.people, you))
            val yoursLabel = stringResource(R.string.chat_reaction_yours)
            // Say what a double tap does: it adds or takes back your reaction, for everyone.
            val toggleLabel = stringResource(if (mine) R.string.chat_reaction_remove else R.string.chat_reaction_add)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    // A 48dp touch area around the small chip, without making it look bigger.
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .background(
                        if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    )
                    // Yours is outlined too, so it can be told without the tint.
                    .then(if (mine) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                    .focusHighlight(shape)
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = toggleLabel,
                        onLongClickLabel = whoLabel,
                        onLongClick = { onShowWho(g.text) },
                        onClick = { onToggle(g.text, mine) },
                    )
                    .clearAndSetSemantics {
                        contentDescription = description
                        if (mine) stateDescription = yoursLabel
                    }
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = g.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.widthIn(max = 120.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                // Always shown, so a chip does not resize when someone joins it.
                Text(
                    text = " ${g.people.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val shape = RoundedCornerShape(10.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .focusHighlight(shape)
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.chat_react_custom),
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Who reacted to an item. A chip per reaction filters the list, with All first; All lists each
 * person once with the reactions they used. [selected] is the reaction shown, or null for all.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReactionDetailsSheet(
    item: HistoryItem,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // Same order as the chips under the item.
    val ordered = reactionGroups(item)
    val everyone = remember(ordered) {
        val byPerson = LinkedHashMap<String, Pair<HistoryItem.Reaction, MutableList<String>>>()
        for (g in ordered) {
            for (p in g.people) byPerson.getOrPut(p.from) { p to mutableListOf() }.second.add(g.text)
        }
        byPerson.values.map { (p, used) -> p to used.toList() }
    }
    val rows: List<Pair<HistoryItem.Reaction, List<String>>> =
        if (selected == null) everyone else ordered.firstOrNull { it.text == selected }?.people.orEmpty().map { it to emptyList() }
    val youLabel = stringResource(R.string.chat_reaction_you)

    // Named as a pane, so the screen reader says which sheet opened.
    val sheetTitle = stringResource(R.string.chat_reactions_title)
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.semantics { paneTitle = sheetTitle }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                text = sheetTitle,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selected == null,
                    onClick = { onSelect(null) },
                    label = { Text("${stringResource(R.string.chat_reactions_all)} ${everyone.size}") },
                    modifier = Modifier.focusHighlight(RoundedCornerShape(8.dp)),
                )
                for (g in ordered) {
                    FilterChip(
                        selected = selected == g.text,
                        onClick = { onSelect(g.text) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(g.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                                Text(" ${g.people.size}")
                            }
                        },
                        modifier = Modifier.focusHighlight(RoundedCornerShape(8.dp)),
                    )
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(rows) { (person, used) ->
                    ListItem(
                        headlineContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = person.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (person.own) {
                                    Text(" ($youLabel)", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        },
                        trailingContent = if (used.isEmpty()) null else {
                            { Text(used.joinToString(" "), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp)) }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Custom reaction: typed, since a reaction can be any short text, not just emoji, or chosen with
 * the emoji picker, its search and skin tone, from the button in the field. [onSend] gets what to
 * react with; the dialog then closes with [onDismiss]. [key] is the item, so another starts empty.
 */
@Composable
internal fun CustomReactionDialog(key: Long, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var reactionText by remember(key) { mutableStateOf("") }
    var pickingEmoji by remember(key) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // In the field to start with, and back in it once the picker closes, to send or add to it.
    LaunchedEffect(key, pickingEmoji) { if (!pickingEmoji) runCatching { focusRequester.requestFocus() } }
    if (pickingEmoji) {
        EmojiPickerSheet(
            onPick = { e ->
                // Left out where it would go past the limit, rather than cut in two.
                if (reactionText.length + e.length <= REACTION_MAX) reactionText += e
                pickingEmoji = false
            },
            onDismiss = { pickingEmoji = false },
            tone = EmojiRecents.tone(ctx),
            onTone = { EmojiRecents.setTone(ctx, it) },
        )
    }

    val reactionLabel = stringResource(R.string.chat_react_custom_hint)
    fun send() {
        val t = reactionText.trim()
        if (t.isNotEmpty()) onSend(t)
        onDismiss()
    }
    KitDialog(
        title = stringResource(R.string.chat_react_custom),
        onDismiss = onDismiss,
        confirm = DialogAction(
            stringResource(R.string.chat_react_send),
            blockedBy = if (reactionText.isBlank()) stringResource(R.string.kit_needed, reactionLabel) else null,
        ) { send() },
        contentTakesFocus = true,
    ) {
        KitField(
            value = reactionText,
            // A reaction is a label, not a reply.
            onValueChange = { reactionText = it.replace("\n", "") },
            label = reactionLabel,
            modifier = Modifier.focusRequester(focusRequester),
            required = true,
            error = if (tried && reactionText.isBlank()) stringResource(R.string.kit_needed, reactionLabel) else null,
            maxLength = REACTION_MAX,
            imeAction = ImeAction.Send,
            onImeAction = { send() },
            // The emoji picker, for an emoji not on the quick row.
            trailing = {
                IconButton(onClick = { pickingEmoji = true }, modifier = Modifier.focusHighlight(CircleShape)) {
                    Icon(Icons.Filled.EmojiEmotions, contentDescription = stringResource(R.string.chat_cd_emoji))
                }
            },
        )
    }
}
