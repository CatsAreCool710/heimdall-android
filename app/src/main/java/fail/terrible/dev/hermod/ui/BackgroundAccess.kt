// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.collectAsState
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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

/** Whether Android lets Hermod run in the background without stopping it to save battery. */
fun isUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

/** [isUnrestricted], read again each time Hermod comes back on screen, as from the prompt. */
@Composable
fun rememberUnrestricted(): Boolean {
    val ctx = LocalContext.current
    var unrestricted by remember { mutableStateOf(isUnrestricted(ctx)) }
    LifecycleResumeEffect(Unit) {
        unrestricted = isUnrestricted(ctx)
        onPauseOrDispose { }
    }
    return unrestricted
}

/**
 * Asks Android to let Hermod run unrestricted in the background: the system's own "Let app
 * always run in the background?" prompt. Phones that don't offer it get the battery optimisation
 * list, to find Hermod there. As Heidrun asks.
 */
@SuppressLint("BatteryLife") // A push-to-talk app holding a connection open: a use Play allows.
fun requestUnrestricted(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${context.packageName}"))
    if (runCatching { context.startActivity(direct) }.isFailure) {
        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}

/**
 * Asks once, after logging in, to show notifications: the service's, with Talk, Reply and Quit,
 * and what needs doing after a restart. Without them the service still runs, unseen.
 */
@Composable
fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ctx = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}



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
 * Asks once, after the first login, for Nearby devices, when Hermod starts after a restart:
 * Android 17 mutes voice from a service started at boot unless the app holds it.
 */
@Composable
fun AskForBluetooth() {
    val ctx = LocalContext.current
    val s by fail.terrible.dev.hermod.settings.Phone.settings.collectAsState()
    var showing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (s.startAfterRestart && !s.bluetoothAsked && !hasBluetooth(ctx)) showing = true
    }
    if (showing) {
        BluetoothAskDialog {
            showing = false
            fail.terrible.dev.hermod.settings.Phone.update(ctx) { it.copy(bluetoothAsked = true) }
        }
    }
}

/**
 * Whether Hermod holds Nearby devices, under Start when the phone restarts: without it, what
 * will not work, Allow Bluetooth access, and Hermod's app settings for when Android no longer asks.
 */
@Composable
fun BluetoothStatus(asking: Boolean, onAsk: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasBluetooth(ctx)) }
    LifecycleResumeEffect(asking) {
        granted = hasBluetooth(ctx)
        onPauseOrDispose { }
    }
    if (granted) return
    Text(stringResource(R.string.bluetooth_missing))
    KitButton(icon = Icons.Filled.Bluetooth, label = stringResource(R.string.bluetooth_allow), onClick = onAsk)
    KitButton(icon = Icons.Filled.Settings, label = stringResource(R.string.bluetooth_app_settings), onClick = { openAppSettings(ctx) })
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
private fun distributorName(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)
