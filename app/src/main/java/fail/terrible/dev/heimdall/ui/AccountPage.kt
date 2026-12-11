// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.engine.Device
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.InfoDialog
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.FieldKind
import fail.terrible.dev.heimdall.ui.kit.KitField
import fail.terrible.dev.heimdall.ui.kit.KitNumberField

/**
 * The account, as pages of its own: your name, status and bot mark; your password, recovery key
 * and the account's web page; the devices that stay logged in, and linking a new one; and the
 * invitations to the server you made. Logging out is here too.
 */
@Composable
fun AccountPage(state: ConnectionState, open: (SettingsPage) -> Unit) {
    val ctx = LocalContext.current
    Text(state.address)
    for (p in listOf(SettingsPage.ACCOUNT_PROFILE, SettingsPage.ACCOUNT_SECURITY, SettingsPage.ACCOUNT_DEVICES, SettingsPage.ACCOUNT_INVITES)) {
        KitButton(label = stringResource(p.title), onClick = { open(p) }, style = ButtonStyle.TONAL, modifier = rememberReturnFocus(p))
    }
    state.webPage("/account")?.let { url ->
        KitButton(label = stringResource(R.string.account_web), onClick = {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        })
    }
    Heading(stringResource(R.string.menu_log_out))
    KitButton(label = stringResource(R.string.menu_log_out), onClick = { Connection.logOut(forget = true) }, destructive = true)
}

/** Your display name and status, and whether the account is a bot. */
@Composable
fun ProfilePage(state: ConnectionState) {
    Heading(stringResource(R.string.account_display_name))
    var name by rememberSaveable(state.displayName) { mutableStateOf(state.displayName) }
    KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.account_display_name), hint = stringResource(R.string.account_display_name_about))
    KitButton(label = stringResource(R.string.account_save_name), onClick = { Connection.setDisplayName(name.trim()) }, enabled = name.trim() != state.displayName)

    Heading(stringResource(R.string.account_status))
    StatusChoices(state)

    Heading(stringResource(R.string.account_bot))
    when {
        state.bot -> {
            Text(stringResource(R.string.account_bot_is))
            KitButton(label = stringResource(R.string.account_bot_stop), onClick = { Connection.askBot(null) })
        }
        state.botPending -> {
            Text(stringResource(R.string.account_bot_pending))
            KitButton(label = stringResource(R.string.account_bot_withdraw), onClick = { Connection.askBot(null) })
        }
        else -> {
            var about by rememberSaveable { mutableStateOf("") }
            Text(stringResource(R.string.account_bot_about))
            KitField(value = about, onValueChange = { about = it }, label = stringResource(R.string.account_bot_what), singleLine = false)
            KitButton(label = stringResource(R.string.account_bot_ask), enabled = about.isNotBlank(), onClick = { Connection.askBot(about.trim()) })
        }
    }
}

/** Changing the password, and a new recovery key. */
@Composable
fun SecurityPage(state: ConnectionState) {
    Heading(stringResource(R.string.account_password))
    // Never saved: kept only while typed, and cleared once sent.
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    KitField(value = current, onValueChange = { current = it }, label = stringResource(R.string.account_password_current), kind = FieldKind.PASSWORD)
    KitField(value = new, onValueChange = { new = it }, label = stringResource(R.string.account_password_new), kind = FieldKind.PASSWORD)
    KitButton(
        label = stringResource(R.string.account_password_change),
        enabled = current.isNotEmpty() && new.isNotEmpty(),
        onClick = { Connection.changePassword(current, new); current = ""; new = "" },
    )

    Heading(stringResource(R.string.account_recovery))
    var confirmRecovery by remember { mutableStateOf(false) }
    KitButton(label = stringResource(R.string.account_new_recovery), onClick = { confirmRecovery = true })
    if (confirmRecovery) {
        ConfirmDialog(
            title = stringResource(R.string.account_new_recovery),
            body = stringResource(R.string.account_new_recovery_about),
            confirmLabel = stringResource(R.string.account_new_recovery_confirm),
            onConfirm = { confirmRecovery = false; Connection.setUpRecovery() },
            onDismiss = { confirmRecovery = false },
            destructive = false,
        )
    }
    state.recoveryWords?.let { words ->
        // Shown once, to write down: never copied, never logged, gone when closed.
        InfoDialog(title = stringResource(R.string.account_recovery_words), onDismiss = { Connection.forgetRecoveryWords() }) {
            Text(stringResource(R.string.account_recovery_words_about))
            Text(words)
        }
    }
}

/** The devices that stay logged in, and linking a new one by its code, typed or scanned. */
@Composable
fun DevicesPage(state: ConnectionState) {
    DevicesList(state.devices)
    Heading(stringResource(R.string.account_link))
    var code by rememberSaveable { mutableStateOf("") }
    val scan = rememberQrScanner { code = it }
    if (state.linkRequested) Text(stringResource(R.string.account_link_requested))
    KitField(value = code, onValueChange = { code = it }, label = stringResource(R.string.account_link_code), hint = stringResource(R.string.account_link_code_about))
    KitButton(label = stringResource(R.string.qr_scan), onClick = scan)
    KitButton(label = stringResource(R.string.account_link), onClick = { Connection.linkDevice(code); code = "" }, enabled = code.isNotBlank())
}

/**
 * Invitations to the server: making one, for some people within some days, shown as a link and
 * QR code to give, and the ones made, to take back.
 */
@Composable
fun InvitesPage(state: ConnectionState) {
    LaunchedEffect(Unit) { Connection.listInvites() }
    var uses by rememberSaveable { mutableIntStateOf(1) }
    var days by rememberSaveable { mutableIntStateOf(7) }
    Text(stringResource(R.string.invites_about))
    KitNumberField(value = uses, range = 1..100, onCommit = { uses = it }, label = stringResource(R.string.invites_uses))
    KitNumberField(value = days, range = 1..365, onCommit = { days = it }, label = stringResource(R.string.invites_days))
    KitButton(label = stringResource(R.string.invites_make), onClick = { Connection.createInvite(uses, days) })
    state.newInvite?.let { invite ->
        LinkDialog(
            title = stringResource(R.string.invites_new),
            about = stringResource(R.string.invites_new_about, invite.code),
            link = invite.link,
            secret = true,
            onDismiss = { Connection.forgetNewInvite(); Connection.listInvites() },
        )
    }
    Heading(stringResource(R.string.invites_made))
    val invites = state.invites
    if (invites == null) {
        Text(stringResource(R.string.loading))
    } else {
        ItemsWithButtons(invites, stringResource(R.string.invites_none), { i ->
            val expires = DateUtils.getRelativeTimeSpanString(i.expiresAt * 1000).toString()
            stringResource(R.string.invites_line, i.usesLeft, i.used, expires)
        }) { i ->
            KitButton(label = stringResource(R.string.invites_revoke), onClick = { Connection.revokeInvite(i.id); Connection.listInvites() })
        }
    }
}

@Composable
private fun DevicesList(devices: List<Device>?) {
    var forgetting by remember { mutableStateOf<Device?>(null) }
    if (devices == null) {
        KitButton(label = stringResource(R.string.account_show_devices), onClick = { Connection.listDevices() })
        return
    }
    for (d in devices) {
        val seen = DateUtils.getRelativeTimeSpanString((d.lastSeen ?: d.createdAt) * 1000).toString()
        val said = if (d.thisDevice) stringResource(R.string.account_this_device, d.name) else stringResource(R.string.account_device, d.name, seen)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(said, Modifier.weight(1f))
            if (!d.thisDevice) {
                KitButton(
                    label = stringResource(R.string.account_forget),
                    description = stringResource(R.string.account_forget_device, d.name),
                    onClick = { forgetting = d },
                    style = ButtonStyle.TEXT,
                    compact = true,
                )
            }
        }
    }
    forgetting?.let { d ->
        ConfirmDialog(
            title = stringResource(R.string.account_forget_device, d.name),
            body = stringResource(R.string.account_forget_about),
            confirmLabel = stringResource(R.string.account_forget),
            onConfirm = { forgetting = null; Connection.forgetDevice(d.id) },
            onDismiss = { forgetting = null },
        )
    }
}
