// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import androidx.compose.material.icons.filled.Tune
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonObject
import fail.terrible.dev.heimdall.ui.kit.SwitchRow
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.ChoiceSetting
import fail.terrible.dev.heimdall.ui.kit.LocalFeedback
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import fail.terrible.dev.heimdall.engine.EngineEvent
import fail.terrible.dev.heimdall.engine.ServerSettings
import fail.terrible.dev.heimdall.ui.kit.PagedScreen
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
    SETTINGS(R.string.server_settings, Icons.Filled.Tune, ownerOnly = true),
    SERVER(R.string.admin_server, Icons.Filled.Dns, ownerOnly = true),
}

@Composable
fun AdminScreen(state: ConnectionState, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<AdminPage?>(null) }
    var cameFrom by remember { mutableStateOf<AdminPage?>(null) }
    val back = { val from = page; if (from != null) { cameFrom = from; page = null } else onBack() }
    LaunchedEffect(Unit) { Connection.adminState() }
    PagedScreen(stringResource(page?.title ?: R.string.admin_title), page, back) {
                val admin = state.adminState
                when {
                    !state.admin -> Text(stringResource(R.string.admin_not))
                    page == null -> AdminPages(state, cameFrom) { cameFrom = null; page = it }
                    admin == null -> Text(stringResource(R.string.loading))
                    else -> when (page) {
                        AdminPage.SIGNUPS -> SignupsPage(admin)
                        AdminPage.ACCOUNTS -> AccountsPage(admin, state.owner)
                        AdminPage.BOTS -> BotsPage(admin)
                        AdminPage.MESSAGES -> MessagesPage()
                        AdminPage.SETTINGS -> ServerSettingsPage(admin.settings)
                        AdminPage.SERVER -> ServerPage()
                        null -> Unit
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
private fun SignupsPage(admin: AdminState) {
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
            AskFirstButton(
                icon = Icons.Filled.Block, label = stringResource(R.string.admin_disable),
                description = stringResource(R.string.admin_disable_named, a.name),
                title = stringResource(R.string.admin_disable_title, a.name),
                question = stringResource(R.string.admin_disable_body),
                onConfirm = { Connection.admin("disable") { put("name", a.name) } },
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

/**
 * The owners' Server settings, as the desktop's dialog: the name, who may sign up, the longest
 * turn, how much history is kept, invitations and announcements. Saved together; checked first
 * as the server will check them, and asked about first when less history would be kept, since
 * the rest is then deleted for everyone.
 */
@Composable
private fun ServerSettingsPage(now: ServerSettings) {
    val tell = LocalFeedback.current
    val unchanged = stringResource(R.string.server_settings_unchanged)
    var name by rememberSaveable(now) { mutableStateOf(now.name.orEmpty()) }
    var signups by rememberSaveable(now) { mutableStateOf(now.signups) }
    var talk by rememberSaveable(now) { mutableIntStateOf(now.talkSeconds) }
    var textDays by rememberSaveable(now) { mutableIntStateOf(now.history.textDays) }
    var textCount by rememberSaveable(now) { mutableIntStateOf(now.history.textCount) }
    var voiceHours by rememberSaveable(now) { mutableIntStateOf(now.history.voiceHours) }
    var voiceCount by rememberSaveable(now) { mutableIntStateOf(now.history.voiceCount) }
    var members by rememberSaveable(now) { mutableStateOf(now.invites.members) }
    var inviteDays by rememberSaveable(now) { mutableIntStateOf(now.invites.days) }
    var perMember by rememberSaveable(now) { mutableIntStateOf(now.invites.perMember) }
    var announceDays by rememberSaveable(now) { mutableIntStateOf(now.announcementDays) }
    var lessHistory by remember { mutableStateOf<JsonObject?>(null) }

    KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.server_settings_name),
        hint = stringResource(R.string.server_settings_name_about), modifier = Modifier.fillMaxWidth())
    ChoiceSetting(
        label = stringResource(R.string.admin_signup_mode),
        choices = listOf(
            Choice(SignupMode.CLOSED, stringResource(R.string.admin_signup_closed)),
            Choice(SignupMode.APPROVAL, stringResource(R.string.admin_signup_approval)),
            Choice(SignupMode.OPEN, stringResource(R.string.admin_signup_open)),
        ),
        selected = signups,
        onSelect = { signups = it },
    )
    KitNumberField(value = talk, range = 1..600, onCommit = { talk = it }, label = stringResource(R.string.admin_talk_seconds),
        hint = stringResource(R.string.server_settings_talk_about))
    Heading(stringResource(R.string.server_settings_history))
    KitNumberField(value = textDays, range = 0..3650, onCommit = { textDays = it }, label = stringResource(R.string.server_settings_text_days))
    KitNumberField(value = textCount, range = 0..1_000_000, onCommit = { textCount = it }, label = stringResource(R.string.server_settings_text_count))
    KitNumberField(value = voiceHours, range = 0..8760, onCommit = { voiceHours = it }, label = stringResource(R.string.server_settings_voice_hours))
    KitNumberField(value = voiceCount, range = 0..100_000, onCommit = { voiceCount = it }, label = stringResource(R.string.server_settings_voice_count))
    Heading(stringResource(R.string.server_settings_invites))
    SwitchRow(label = stringResource(R.string.server_settings_members_invite), checked = members, onCheckedChange = { members = it })
    KitNumberField(value = inviteDays, range = 1..365, onCommit = { inviteDays = it }, label = stringResource(R.string.server_settings_invite_days))
    KitNumberField(value = perMember, range = 0..1000, onCommit = { perMember = it }, label = stringResource(R.string.server_settings_per_member))
    KitNumberField(value = announceDays, range = 1..365, onCommit = { announceDays = it }, label = stringResource(R.string.server_settings_announcement_days))

    KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.save), style = ButtonStyle.FILLED, onClick = {
        // Only what changed, as the server's SettingsChange takes it.
        val change = buildJsonObject {
            val typed = name.trim()
            if (typed != now.name.orEmpty()) put("name", typed)
            if (signups != now.signups) put("signups", EngineEvent.json.encodeToJsonElement(SignupMode.serializer(), signups))
            if (talk != now.talkSeconds) put("talk_seconds", talk)
            if (textDays != now.history.textDays) put("text_days", textDays)
            if (textCount != now.history.textCount) put("text_count", textCount)
            if (voiceHours != now.history.voiceHours) put("voice_hours", voiceHours)
            if (voiceCount != now.history.voiceCount) put("voice_count", voiceCount)
            if (members != now.invites.members) put("members_invite", members)
            if (inviteDays != now.invites.days) put("invite_days", inviteDays)
            if (perMember != now.invites.perMember) put("invites_per_member", perMember)
            if (announceDays != now.announcementDays) put("announcement_days", announceDays)
        }
        val check = Connection.checkServerSettings(now, change)
        when {
            check.problem != null -> tell(check.problem!!)
            !check.changes -> tell(unchanged)
            check.lessHistory -> lessHistory = change
            else -> Connection.setServerSettings(change)
        }
    })
    lessHistory?.let { change ->
        ConfirmDialog(
            title = stringResource(R.string.server_settings),
            body = stringResource(R.string.server_settings_less_history),
            confirmLabel = stringResource(R.string.save),
            onConfirm = { lessHistory = null; Connection.setServerSettings(change) },
            onDismiss = { lessHistory = null },
        )
    }
}

/** The owners' own: restarting the server. */
@Composable
private fun ServerPage() {
    var restartIn by rememberSaveable { mutableIntStateOf(5) }
    var reason by rememberSaveable { mutableStateOf("") }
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
