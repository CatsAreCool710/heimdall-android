// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import fail.terrible.dev.heimdall.engine.SortOrder
import fail.terrible.dev.heimdall.engine.Target
import fail.terrible.dev.heimdall.ui.kit.ChoiceDialog
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.RadioGroup
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.ui.kit.ActionsMenuButton
import fail.terrible.dev.heimdall.ui.kit.announcedWhenSettled

/**
 * The two lists, Channels and Contacts, as tabs, as on the desktop. Each row is one stop, its
 * name first, then what the desktop app says of it. Choosing a row chooses who the talk button
 * at the bottom talks to; opening a conversation comes with step 6.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(state: ConnectionState, onChecks: () -> Unit) {
    val res = LocalContext.current.resources
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    if (sorting) SortDialog(state) { sorting = false }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.address) },
                actions = {
                    ActionsMenuButton(stringResource(R.string.more_options)) { close ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_sort)) }, onClick = { close(); sorting = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_checks)) }, onClick = { close(); onChecks() })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_log_out)) },
                            onClick = { close(); Connection.logOut(forget = true) },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.phase == ConnectionState.Phase.RECONNECTING) {
                val text = stringResource(R.string.reconnecting)
                Text(text, Modifier.padding(16.dp).announcedWhenSettled(text), color = MaterialTheme.colorScheme.error)
            }
            // Read out when it came (Connection); kept here to be found again.
            state.warning?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
            PrimaryTabRow(selectedTabIndex = tab) {
                ListTab(tab == 0, { tab = 0 }, stringResource(R.string.lists_channels), ConversationRows.channelsTab(res, state.channels, state.missed))
                ListTab(tab == 1, { tab = 1 }, stringResource(R.string.lists_contacts), ConversationRows.contactsTab(res, state.contacts, state.missed))
            }
            // In the order the engine sends: pinned first, then as the lists are sorted.
            val rows: List<Row> = if (tab == 0) {
                state.channels.map { Row(it.target, it.name, ConversationRows.channel(res, it, state.missed[it.target] ?: 0), it.pinned, it.localPinned) }
            } else {
                state.contacts.map {
                    Row(
                        it.target, ConversationRows.contactName(it), ConversationRows.contact(res, it, state.missed[it.target] ?: 0),
                        it.pinned, it.localPinned,
                    )
                }
            }
            if (rows.isEmpty()) {
                Text(
                    stringResource(if (tab == 0) R.string.lists_no_channels else R.string.lists_no_contacts),
                    Modifier.padding(16.dp),
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(rows, key = { it.target.toJson() }) { row ->
                    ConversationRow(row, row.target == state.selected)
                }
            }
            TalkButton(state.selected, state.selected?.let { selectedName(state, it) }, state.talking)
        }
    }
}

/** How the chosen conversation is read on the talk button. */
private fun selectedName(state: ConnectionState, target: Target): String = when (target.kind) {
    Target.Kind.CHANNEL -> target.name
    Target.Kind.CONTACT -> state.contacts.firstOrNull { it.name == target.name }?.let(ConversationRows::contactName) ?: target.name
}

/** A row of either list, as shown and read. */
private data class Row(
    val target: Target,
    val name: String,
    val details: String,
    val pinned: Boolean,
    val localPinned: Boolean?,
)

/**
 * One stop: its name and details, and whether it is the one chosen. Double tap (a tap) chooses it
 * for the talk button. Pinning is in its actions (TalkBack's actions menu), and in a menu on a
 * long press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(row: Row, chosen: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val actions = pinActions(row)
    Box {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .combinedClickable(
                    onClick = { Connection.select(row.target) },
                    onLongClick = if (actions.isEmpty()) null else ({ menu = true }),
                )
                .clearAndSetSemantics {
                    contentDescription = "${row.name}, ${row.details}"
                    selected = chosen
                    onClick { Connection.select(row.target); true }
                    customActions = actions.map { (label, act) -> CustomAccessibilityAction(label) { act(); true } }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(row.name, style = MaterialTheme.typography.bodyLarge)
            Text(row.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            for ((label, act) in actions) {
                DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; act() })
            }
        }
    }
}

/** What can be done about a row's pin: on every device, and on this phone, leaving out what it already is. */
@Composable
private fun pinActions(row: Row): List<Pair<String, () -> Unit>> {
    val everywhere = if (row.pinned) {
        stringResource(R.string.unpin_everywhere) to { Connection.setPinned(row.target, false) }
    } else {
        stringResource(R.string.pin_everywhere) to { Connection.setPinned(row.target, true) }
    }
    val here = listOf(
        true to stringResource(R.string.pin_here),
        false to stringResource(R.string.unpin_here),
        null to stringResource(R.string.pin_as_account),
    ).filter { it.first != row.localPinned }
        .map { (value, label) -> label to { Connection.setLocalPinned(row.target, value) } }
    return listOf(everywhere) + here
}

/** How the lists are sorted, on this phone and on every device. The engine says what changed. */
@Composable
private fun SortDialog(state: ConnectionState, onClose: () -> Unit) {
    val orders = listOf(
        SortOrder.ADDED to stringResource(R.string.sort_added),
        SortOrder.NAME to stringResource(R.string.sort_name),
        SortOrder.ONLINE_FIRST to stringResource(R.string.sort_online_first),
        SortOrder.RECENT to stringResource(R.string.sort_recent),
    )
    ChoiceDialog(
        title = stringResource(R.string.sort_title),
        onDismiss = onClose,
        choices = emptyList(),
        dismissLabel = stringResource(R.string.close),
    ) {
        Heading(stringResource(R.string.sort_here))
        RadioGroup(
            listOf(Choice<SortOrder?>(null, stringResource(R.string.sort_as_account))) + orders.map { Choice<SortOrder?>(it.first, it.second) },
            state.sortHere,
            { Connection.setLocalSort(it) },
        )
        Heading(stringResource(R.string.sort_everywhere))
        RadioGroup(orders.map { Choice(it.first, it.second) }, state.sortAccount, { Connection.setSort(it) })
    }
}

/** A list's tab: its name, and under it how many are online, read together. */
@Composable
private fun ListTab(selected: Boolean, onClick: () -> Unit, name: String, details: String) {
    Tab(
        selected = selected,
        onClick = onClick,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(name)
                Text(details, style = MaterialTheme.typography.labelSmall)
            }
        },
    )
}
