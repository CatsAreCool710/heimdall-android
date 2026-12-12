// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import fail.terrible.dev.heimdall.ui.kit.IconMenuItem
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.HearingDisabled
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Circle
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
import androidx.activity.compose.BackHandler
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
 * The two lists, Channels and Contacts, as tabs, as on the desktop, and the open conversation.
 * On a phone held upright a conversation opens over the lists, and Back returns to them; on a wide
 * screen (landscape, a tablet) it opens beside them. Android's list-and-detail layout chooses.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun ConversationsScreen(state: ConnectionState, menu: MainMenu) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val singlePane = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Hidden ||
        navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Hidden
    val shownKey = navigator.currentDestination?.contentKey
    val listShownAlone = singlePane && navigator.currentDestination?.pane == ListDetailPaneScaffoldRole.List
    // Back to the lists on a phone: the conversation is closed, so its messages count as unread.
    LaunchedEffect(listShownAlone) { if (listShownAlone) Connection.close() }
    // Back from a conversation shown alone returns to the lists. Said here as well as by the
    // scaffold, which listens for back through a newer system than this app's activity has.
    BackHandler(enabled = navigator.canNavigateBack()) { scope.launch { navigator.navigateBack() } }
    // The service's notification has Talk, Reply and Quit.
    AskForNotifications()
    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            NamedPane(stringResource(R.string.pane_conversations)) {
                ListsPane(state, menu) { target ->
                    Connection.open(target)
                    scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, target.toJson()) }
                }
            }
        },
        detailPane = {
            val target = shownKey?.let { runCatching { Target.fromJson(it) }.getOrNull() }
            // Named by the conversation open, or as the place one opens.
            NamedPane(target?.let { conversationName(LocalContext.current.resources, state, it) } ?: stringResource(R.string.pane_conversation)) {
                if (target == null) {
                    Text(stringResource(R.string.choose_conversation), Modifier.padding(24.dp))
                } else {
                    // After the app was away, the engine is asked for the history again.
                    LaunchedEffect(target) { if (state.open != target) Connection.open(target) }
                    ConversationScreen(
                        state,
                        target,
                        onBack = if (singlePane) ({ scope.launch { navigator.navigateBack() } }) else null,
                    )
                }
            }
        },
    )
}

/** The lists, with the account's menu. [onOpen] opens a conversation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListsPane(state: ConnectionState, menu: MainMenu, onOpen: (Target) -> Unit) {
    val res = LocalContext.current.resources
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    if (sorting) SortDialog(state) { sorting = false }
    var action by rememberSaveable { mutableStateOf<ListAction?>(null) }
    action?.let { ListActionDialog(it, state, onDismiss = { action = null }) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.address) },
                actions = {
                    ActionsMenuButton(stringResource(R.string.more_options)) { close ->
                        // As the desktop's menus: status, conversations, talking, then the app.
                        @Composable
                        fun item(label: String, icon: ImageVector, act: () -> Unit) =
                            IconMenuItem(label, icon) { close(); act() }
                        val waiting = state.invitations.size + state.contactRequests.size
                        item(stringResource(R.string.menu_status), Icons.Filled.Circle) { action = ListAction.STATUS }
                        item(stringResource(R.string.menu_new_channel), Icons.Filled.AddCircle) { action = ListAction.NEW_CHANNEL }
                        item(stringResource(R.string.menu_add_channel), Icons.Filled.Tag) { action = ListAction.ADD_CHANNEL }
                        item(stringResource(R.string.menu_add_contact), Icons.Filled.PersonAdd) { action = ListAction.ADD_CONTACT }
                        item(
                            if (waiting > 0) stringResource(R.string.menu_invitations_waiting, waiting)
                            else stringResource(R.string.menu_invitations),
                            Icons.Filled.Mail,
                        ) { action = ListAction.INVITATIONS }
                        item(stringResource(R.string.menu_join_link), Icons.Filled.QrCodeScanner) { action = ListAction.JOIN_LINK }
                        item(stringResource(if (state.deafened) R.string.menu_undeafen else R.string.menu_deafen), if (state.deafened) Icons.Filled.Hearing else Icons.Filled.HearingDisabled) {
                            Connection.setDeafened(!state.deafened)
                        }
                        item(stringResource(if (state.vox) R.string.menu_vox_off else R.string.menu_vox_on), if (state.vox) Icons.Filled.MicOff else Icons.Filled.Mic) {
                            Connection.setVox(!state.vox)
                        }
                        item(stringResource(R.string.menu_sort), Icons.AutoMirrored.Filled.Sort) { sorting = true }
                        item(stringResource(R.string.motd_title), Icons.Filled.Campaign) { action = ListAction.MOTD }
                        if (state.role != null) item(stringResource(R.string.admin_title), Icons.Filled.AdminPanelSettings) { menu.admin() }
                        item(stringResource(R.string.settings_title), Icons.Filled.Settings) { menu.settings() }
                        item(stringResource(R.string.menu_about), Icons.Filled.Info) { menu.about() }
                        item(stringResource(R.string.menu_exit), Icons.AutoMirrored.Filled.ExitToApp) { menu.exit() }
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
                state.channels.map {
                    Row(it.target, it.name, ConversationRows.channel(res, it, state.missed[it.target] ?: 0, state.unread[it.target] ?: 0), it.pinned, it.localPinned)
                }
            } else {
                state.contacts.map {
                    Row(
                        it.target, ConversationRows.contactName(res, it),
                        ConversationRows.contact(res, it, state.missed[it.target] ?: 0, state.unread[it.target] ?: 0),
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
                    ConversationRow(row, row.target == state.open, onOpen)
                }
            }
        }
    }
}

/** What the lists' menu opens beyond its own dialogs: the other screens, and leaving. */
class MainMenu(val settings: () -> Unit, val admin: () -> Unit, val about: () -> Unit, val exit: () -> Unit)

/** A row of either list, as shown and read. */
private data class Row(
    val target: Target,
    val name: String,
    val details: String,
    val pinned: Boolean,
    val localPinned: Boolean?,
)

/**
 * One stop: its name and details, and whether it is the conversation open beside the lists.
 * Double tap (a tap) opens it. Pinning is in its actions (TalkBack's actions menu), and in a menu
 * on a long press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(row: Row, open: Boolean, onOpen: (Target) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val actions = pinActions(row.target, row.pinned, row.localPinned)
    Box {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .combinedClickable(onClick = { onOpen(row.target) }, onLongClick = { menu = true })
                .clearAndSetSemantics {
                    contentDescription = "${row.name}, ${row.details}"
                    // Only the conversation open beside the lists is marked: rows open their
                    // conversation, so marking each would have TalkBack say "not selected" on every one.
                    if (open) selected = true
                    onClick { onOpen(row.target); true }
                    customActions = actions.map { (label, act) -> CustomAccessibilityAction(label) { act(); true } }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // For the eye: a channel or a person, and pinned. The row is read as its name and details.
                Icon(
                    if (row.target.kind == Target.Kind.CHANNEL) Icons.Filled.Tag else Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.bodyLarge)
                    Text(row.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (row.pinned || row.localPinned == true) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            for ((label, act) in actions) {
                IconMenuItem(label, Icons.Filled.PushPin) { menu = false; act() }
            }
        }
    }
}

/** What can be done about a conversation's pin: on every device, and on this phone, leaving out what it already is. */
@Composable
internal fun pinActions(target: Target, pinned: Boolean, localPinned: Boolean?): List<Pair<String, () -> Unit>> {
    val everywhere = if (pinned) {
        stringResource(R.string.unpin_everywhere) to { Connection.setPinned(target, false) }
    } else {
        stringResource(R.string.pin_everywhere) to { Connection.setPinned(target, true) }
    }
    val here = listOf(
        true to stringResource(R.string.pin_here),
        false to stringResource(R.string.unpin_here),
        null to stringResource(R.string.pin_as_account),
    ).filter { it.first != localPinned }
        .map { (value, label) -> label to { Connection.setLocalPinned(target, value) } }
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
