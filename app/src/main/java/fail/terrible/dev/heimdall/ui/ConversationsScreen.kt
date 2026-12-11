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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.ui.kit.ActionsMenuButton
import fail.terrible.dev.heimdall.ui.kit.announcedWhenSettled
import fail.terrible.dev.heimdall.ui.kit.readsAs

/**
 * The two lists, Channels and Contacts, as tabs, as on the desktop. Each row is one stop, its
 * name first, then what the desktop app says of it. Opening a conversation comes with step 6.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(state: ConnectionState, onChecks: () -> Unit) {
    val res = LocalContext.current.resources
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.address) },
                actions = {
                    ActionsMenuButton(stringResource(R.string.more_options)) { close ->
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
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.lists_channels)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.lists_contacts)) })
            }
            val rows: List<Pair<String, String>> = if (tab == 0) {
                state.channels.map { it.name to ConversationRows.channel(res, it, state.missed[it.target] ?: 0) }
            } else {
                state.contacts.map { ConversationRows.contactName(it) to ConversationRows.contact(res, it, state.missed[it.target] ?: 0) }
            }
            if (rows.isEmpty()) {
                Text(
                    stringResource(if (tab == 0) R.string.lists_no_channels else R.string.lists_no_contacts),
                    Modifier.padding(16.dp),
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(rows, key = { it.first }) { (name, details) ->
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).readsAs("$name, $details")
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                        Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
