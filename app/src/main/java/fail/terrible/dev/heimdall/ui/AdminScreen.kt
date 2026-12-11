// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import fail.terrible.dev.heimdall.ui.kit.AskFirstButton
import fail.terrible.dev.heimdall.ui.kit.SectionRow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.AccountInfo
import fail.terrible.dev.heimdall.engine.AdminState
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.engine.SignupMode
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.ChoicePicker
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitField
import fail.terrible.dev.heimdall.ui.kit.KitNumberField
import kotlinx.serialization.json.put

/**
 * The server's administration, as the desktop's admin menu: accounts, sign-ups and bots for every
 * admin, messages to everyone, and the server itself for its owners only. Laid out as the
 * settings are: a list of pages, Back returning to the list and to the button it left from.
 */
enum class AdminPage(val title: Int, val icon: ImageVector, val ownerOnly: Boolean = false) {
    SIGNUPS(R.string.admin_signups, Icons.Filled.HowToReg),
    ACCOUNTS(R.string.admin_accounts, Icons.Filled.ManageAccounts),
    BOTS(R.string.admin_bots, Icons.Filled.SmartToy),
    MESSAGES(R.string.admin_messages, Icons.Filled.Campaign),
    SERVER(R.string.admin_server, Icons.Filled.Dns, ownerOnly = true),
}

@Composable
fun AdminScreen(state: ConnectionState, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<AdminPage?>(null) }
    var cameFrom by remember { mutableStateOf<AdminPage?>(null) }
    val back = { val from = page; if (from != null) { cameFrom = from; page = null } else onBack() }
    BackHandler { back() }
    LaunchedEffect(Unit) { Connection.adminState() }
    Scaffold { padding ->
        key(page) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KitButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = stringResource(R.string.back), style = ButtonStyle.TEXT, onClick = back)
                Heading(stringResource(page?.title ?: R.string.admin_title), style = MaterialTheme.typography.headlineSmall)
                val admin = state.adminState
                when {
                    !state.admin -> Text(stringResource(R.string.admin_not))
                    page == null -> AdminPages(state, cameFrom) { cameFrom = null; page = it }
                    admin == null -> Text(stringResource(R.string.loading))
                    else -> when (page) {
                        AdminPage.SIGNUPS -> SignupsPage(admin, state.owner)
                        AdminPage.ACCOUNTS -> AccountsPage(admin, state.owner)
                        AdminPage.BOTS -> BotsPage(admin)
                        AdminPage.MESSAGES -> MessagesPage()
                        AdminPage.SERVER -> ServerPage(admin)
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPages(state: ConnectionState, cameFrom: AdminPage?, open: (AdminPage) -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val admin = state.adminState
    for (p in AdminPage.entries.filter { !it.ownerOnly || state.owner }) {
        val count = when (p) {
            AdminPage.SIGNUPS -> admin?.pending?.size
            AdminPage.BOTS -> admin?.bots?.size
            else -> null
        }?.takeIf { it > 0 }
        val label = stringResource(p.title)
        SectionRow(
            label = if (count != null) stringResource(R.string.admin_page_waiting, label, count) else label,
            onClick = { open(p) },
            icon = p.icon,
            takeFocus = cameFrom == p,
        )
    }
    state.webPage("/admin")?.let { url ->
        KitButton(icon = Icons.Filled.OpenInBrowser, label = stringResource(R.string.admin_web), onClick = {
            runCatching { uri.openUri(url) }
        })
    }
}

/** Who may sign up (owners), and the sign-ups waiting for an admin. */
@Composable
private fun SignupsPage(admin: AdminState, owner: Boolean) {
    if (owner) {
        ChoicePicker(
            label = stringResource(R.string.admin_signup_mode),
            choices = listOf(
                SignupMode.CLOSED to stringResource(R.string.admin_signup_closed),
                SignupMode.APPROVAL to stringResource(R.string.admin_signup_approval),
                SignupMode.OPEN to stringResource(R.string.admin_signup_open),
            ),
            current = admin.signups,
        ) { mode ->
            Connection.admin("set_signups") { put("mode", mode.name.lowercase()) }
        }
    }
    Heading(stringResource(R.string.admin_waiting))
    ItemsWithButtons(admin.pending, stringResource(R.string.admin_none_waiting), { p ->
        if (p.note.isBlank()) p.name else stringResource(R.string.admin_signup_note, p.name, p.note)
    }) { p ->
        KitButton(
            icon = Icons.Filled.Check, label = stringResource(R.string.admin_approve),
            description = stringResource(R.string.admin_approve_named, p.name),
            onClick = { Connection.admin("approve") { put("name", p.name) } },
        )
        AskFirstButton(
            icon = Icons.Filled.Close, label = stringResource(R.string.admin_reject),
            description = stringResource(R.string.admin_reject_named, p.name),
            question = stringResource(R.string.ask_reject_signup, p.name),
            onConfirm = { Connection.admin("reject") { put("name", p.name) } },
        )
    }
}

/** Every account: turning one off or on, and (owners) who the admins are. */
@Composable
private fun AccountsPage(admin: AdminState, owner: Boolean) {
    var disabling by remember { mutableStateOf<AccountInfo?>(null) }
    ItemsWithButtons(admin.accounts, stringResource(R.string.admin_no_accounts), { a ->
        listOfNotNull(
            a.name,
            stringResource(R.string.admin_is_owner).takeIf { a.owner },
            stringResource(R.string.admin_is_admin).takeIf { a.admin && !a.owner },
            stringResource(R.string.admin_is_bot).takeIf { a.bot },
            stringResource(R.string.admin_is_disabled).takeIf { a.disabled },
        ).joinToString(", ")
    }) { a ->
        if (a.disabled) {
            KitButton(
                icon = Icons.Filled.CheckCircle, label = stringResource(R.string.admin_enable),
                description = stringResource(R.string.admin_enable_named, a.name),
                onClick = { Connection.admin("enable") { put("name", a.name) } },
            )
        } else if (!a.owner) {
            KitButton(
                icon = Icons.Filled.Block, label = stringResource(R.string.admin_disable),
                description = stringResource(R.string.admin_disable_named, a.name),
                destructive = true,
                onClick = { disabling = a },
            )
        }
        if (owner && !a.owner) {
            AskFirstButton(
                label = stringResource(if (a.admin) R.string.admin_remove_admin else R.string.admin_make_admin),
                description = stringResource(if (a.admin) R.string.admin_remove_admin_named else R.string.admin_make_admin_named, a.name),
                question = stringResource(if (a.admin) R.string.ask_remove_admin else R.string.ask_make_admin, a.name),
                destructive = a.admin,
                onConfirm = { Connection.admin("set_admin") { put("name", a.name); put("admin", !a.admin) } },
            )
        }
    }
    disabling?.let { a ->
        ConfirmDialog(
            title = stringResource(R.string.admin_disable_title, a.name),
            body = stringResource(R.string.admin_disable_body),
            confirmLabel = stringResource(R.string.admin_disable),
            onConfirm = { Connection.admin("disable") { put("name", a.name) }; disabling = null },
            onDismiss = { disabling = null },
        )
    }
}

/** Accounts asking to be marked as bots, and the bots there are. */
@Composable
private fun BotsPage(admin: AdminState) {
    Heading(stringResource(R.string.admin_waiting))
    ItemsWithButtons(admin.bots, stringResource(R.string.admin_none_waiting), { b ->
        if (b.about.isBlank()) b.name else stringResource(R.string.admin_signup_note, b.name, b.about)
    }) { b ->
        KitButton(
            icon = Icons.Filled.Check, label = stringResource(R.string.admin_approve),
            description = stringResource(R.string.admin_approve_named, b.name),
            onClick = { Connection.admin("approve_bot") { put("name", b.name) } },
        )
        AskFirstButton(
            icon = Icons.Filled.Close, label = stringResource(R.string.admin_reject),
            description = stringResource(R.string.admin_reject_named, b.name),
            question = stringResource(R.string.ask_reject_bot, b.name),
            onConfirm = { Connection.admin("reject_bot") { put("name", b.name) } },
        )
    }
    Heading(stringResource(R.string.admin_bots_now))
    ItemsWithButtons(admin.accounts.filter { it.bot }, stringResource(R.string.admin_no_bots), { it.name }) { b ->
        AskFirstButton(
            icon = Icons.Filled.SmartToy, label = stringResource(R.string.admin_unmark_bot),
            description = stringResource(R.string.admin_unmark_bot_named, b.name),
            question = stringResource(R.string.ask_unmark_bot, b.name),
            onConfirm = { Connection.admin("reject_bot") { put("name", b.name) } },
        )
    }
}

/** An announcement to everyone now, and the message of the day. */
@Composable
private fun MessagesPage() {
    var announcement by rememberSaveable { mutableStateOf("") }
    var motd by rememberSaveable { mutableStateOf("") }
    Heading(stringResource(R.string.admin_announce))
    KitField(value = announcement, onValueChange = { announcement = it }, label = stringResource(R.string.admin_announce_text), singleLine = false, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.Campaign, label = stringResource(R.string.admin_announce_send), enabled = announcement.isNotBlank(), onClick = {
        Connection.admin("announce") { put("text", announcement.trim()) }
        announcement = ""
    })
    Heading(stringResource(R.string.motd_title))
    KitField(value = motd, onValueChange = { motd = it }, label = stringResource(R.string.admin_motd_text), singleLine = false, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.admin_motd_set), enabled = motd.isNotBlank(), onClick = {
        Connection.admin("set_motd") { put("motd", motd.trim()) }
    })
    AskFirstButton(icon = Icons.Filled.Clear, label = stringResource(R.string.admin_motd_clear),
        question = stringResource(R.string.ask_clear_motd), onConfirm = { Connection.admin("set_motd") })
}

/** The owners' own: the longest turn on the server, and restarting it. */
@Composable
private fun ServerPage(admin: AdminState) {
    var seconds by rememberSaveable(admin.talkSeconds) { mutableIntStateOf(admin.talkSeconds.coerceIn(1, 600)) }
    var restartIn by rememberSaveable { mutableIntStateOf(5) }
    var reason by rememberSaveable { mutableStateOf("") }
    Heading(stringResource(R.string.admin_talk_limit))
    KitNumberField(value = seconds, range = 1..600, onCommit = { seconds = it }, label = stringResource(R.string.admin_talk_seconds))
    KitButton(icon = Icons.Filled.Timer, label = stringResource(R.string.admin_talk_set), enabled = seconds != admin.talkSeconds, onClick = {
        Connection.admin("set_talk_limit") { put("seconds", seconds) }
    })
    Heading(stringResource(R.string.admin_restart))
    KitNumberField(value = restartIn, range = 1..60, onCommit = { restartIn = it }, label = stringResource(R.string.admin_restart_minutes))
    KitField(value = reason, onValueChange = { reason = it }, label = stringResource(R.string.admin_restart_reason), modifier = Modifier.fillMaxWidth())
    AskFirstButton(icon = Icons.Filled.RestartAlt, label = stringResource(R.string.admin_restart_plan),
        question = pluralStringResource(R.plurals.ask_restart, restartIn, restartIn), onConfirm = {
        Connection.admin("plan_restart") {
            put("seconds", restartIn * 60)
            if (reason.isNotBlank()) put("reason", reason.trim())
        }
    })
    KitButton(icon = Icons.Filled.Cancel, label = stringResource(R.string.admin_restart_cancel), onClick = { Connection.admin("cancel_restart") })
}
