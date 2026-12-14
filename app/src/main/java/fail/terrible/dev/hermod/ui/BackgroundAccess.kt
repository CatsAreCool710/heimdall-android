// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.KitButton
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether Hermod holds Nearby devices (`BLUETOOTH_CONNECT`). */
fun hasBluetooth(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

/** Hermod's page in the phone's app settings, where Nearby devices can be allowed when Android no longer asks. */
fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/**
 * Says why Hermod wants Nearby devices, then lets Android ask. A refusal is said: what will not
 * work, and where to allow it later. [onDone] runs either way.
 */
@Composable
fun BluetoothAskDialog(onDone: () -> Unit) {
    val tell = fail.terrible.dev.hermod.ui.kit.LocalFeedback.current
    val refused = stringResource(R.string.bluetooth_refused)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) tell(refused)
        onDone()
    }
    fail.terrible.dev.hermod.ui.kit.KitDialog(
        title = stringResource(R.string.bluetooth_ask_title),
        onDismiss = { tell(refused); onDone() },
        confirm = fail.terrible.dev.hermod.ui.kit.DialogAction(stringResource(R.string.bluetooth_ask_continue)) {
            launcher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        },
        dismissLabel = stringResource(R.string.bluetooth_ask_not_now),
    ) { Text(stringResource(R.string.bluetooth_ask_body)) }
}

/**
 * Waking by push (UnifiedPush): offered once a distributor is installed, looked for again each
 * time the page comes back; with none, how to get one.
 */
@Composable
fun PushSettings() {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    var distributors by remember { mutableStateOf(fail.terrible.dev.hermod.push.Push.distributors(ctx)) }
    var on by remember { mutableStateOf(fail.terrible.dev.hermod.push.Push.enabled(ctx)) }
    LifecycleResumeEffect(Unit) {
        distributors = fail.terrible.dev.hermod.push.Push.distributors(ctx)
        onPauseOrDispose { }
    }
    fail.terrible.dev.hermod.ui.kit.Heading(stringResource(R.string.push_heading))
    if (distributors.isEmpty()) {
        Text(stringResource(R.string.push_none))
        KitButton(
            icon = Icons.Filled.Download, label = stringResource(R.string.push_choose_one),
            onClick = { runCatching { uri.openUri("https://unifiedpush.org/users/distributors/") } },
        )
        return
    }
    fail.terrible.dev.hermod.ui.kit.SwitchRow(
        label = stringResource(R.string.push_switch),
        checked = on,
        onCheckedChange = {
            on = it
            fail.terrible.dev.hermod.push.Push.setEnabled(ctx, it, vapid = fail.terrible.dev.hermod.engine.Connection.state.value.pushKey)
        },
        description = stringResource(R.string.push_switch_about),
    )
    if (on && distributors.size > 1) {
        var current by remember { mutableStateOf(fail.terrible.dev.hermod.push.Push.current(ctx)) }
        fail.terrible.dev.hermod.ui.kit.ChoiceSetting(
            stringResource(R.string.push_distributor),
            distributors.map { Choice<String?>(it, distributorName(ctx, it)) },
            current,
            { d ->
                current = d
                fail.terrible.dev.hermod.push.Push.setEnabled(ctx, true, d, fail.terrible.dev.hermod.engine.Connection.state.value.pushKey)
            },
        )
    }
}

/** An app's name from its package, for the distributors. */
internal fun distributorName(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)
