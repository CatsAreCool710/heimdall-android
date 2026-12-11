// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Availability
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.engine.Device
import fail.terrible.dev.heimdall.engine.Status
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.InfoDialog
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitField
import fail.terrible.dev.heimdall.ui.kit.RadioGroup

/**
 * The account: your display name and status, the devices that stay logged in, linking a new
 * one, a new recovery key, and logging out. A password and second factors are changed on the
 * server's web page.
 */
@Composable
fun AccountPage(state: ConnectionState) {
    Text(state.address)

    Heading(stringResource(R.string.account_display_name))
    var name by rememberSaveable(state.displayName) { mutableStateOf(state.displayName) }
    KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.account_display_name), hint = stringResource(R.string.account_display_name_about))
    KitButton(label = stringResource(R.string.account_save_name), onClick = { Connection.setDisplayName(name.trim()) }, enabled = name.trim() != state.displayName)

    Heading(stringResource(R.string.account_status))
    RadioGroup(
        listOf(
            Choice(Availability.AVAILABLE, stringResource(R.string.status_available)),
            Choice(Availability.AWAY, stringResource(R.string.status_away)),
            Choice(Availability.BUSY, stringResource(R.string.status_busy), stringResource(R.string.status_busy_about)),
            Choice(Availability.INVISIBLE, stringResource(R.string.status_invisible), stringResource(R.string.status_invisible_about)),
        ),
        state.status.availability,
        { Connection.setStatus(state.status.copy(availability = it)) },
    )
    var message by rememberSaveable(state.status.message) { mutableStateOf(state.status.message) }
    KitField(value = message, onValueChange = { if (it.length <= 100) message = it }, label = stringResource(R.string.account_status_message))
    KitButton(
        label = stringResource(R.string.account_save_status_message),
        onClick = { Connection.setStatus(Status(state.status.availability, message.trim())) },
        enabled = message.trim() != state.status.message,
    )

    Heading(stringResource(R.string.account_devices))
    DevicesList(state.devices)
    var code by rememberSaveable { mutableStateOf("") }
    if (state.linkRequested) Text(stringResource(R.string.account_link_requested))
    KitField(value = code, onValueChange = { code = it }, label = stringResource(R.string.account_link_code), hint = stringResource(R.string.account_link_code_about))
    KitButton(label = stringResource(R.string.account_link), onClick = { Connection.linkDevice(code); code = "" }, enabled = code.isNotBlank())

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

    Heading(stringResource(R.string.menu_log_out))
    KitButton(label = stringResource(R.string.menu_log_out), onClick = { Connection.logOut(forget = true) }, destructive = true)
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
