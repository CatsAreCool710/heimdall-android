/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
* Copyright 2026 Jeremiah Ticket and the Hermod contributors
*
* Copied from Heidrun for Hermod: package renamed; see the commit history for other changes.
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

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.SetupFacts
import fail.terrible.dev.hermod.SetupItem
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.push.Push
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.setupSteps
import fail.terrible.dev.hermod.ui.kit.ButtonStyle
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import fail.terrible.dev.hermod.ui.kit.rememberRefocus
import kotlinx.coroutines.delay

private fun granted(ctx: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

/** Notifications: a permission from Android 13, before it the app's notification switch. */
private fun notificationsAllowed(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) granted(ctx, Manifest.permission.POST_NOTIFICATIONS)
    else NotificationManagerCompat.from(ctx).areNotificationsEnabled()

/** What Hermod has now, from Android and from Push. */
fun readSetupFacts(ctx: Context): SetupFacts = SetupFacts(
    notifications = notificationsAllowed(ctx),
    microphone = granted(ctx, Manifest.permission.RECORD_AUDIO),
    nearbyDevices = hasBluetooth(ctx),
    battery = isUnrestricted(ctx),
    push = Push.enabled(ctx) && Push.distributors(ctx).isNotEmpty(),
)

/** [readSetupFacts], read again each time Hermod comes back on screen, as from Android's settings. */
@Composable
private fun rememberSetupFacts(): MutableState<SetupFacts> {
    val ctx = LocalContext.current
    val facts = remember { mutableStateOf(readSetupFacts(ctx)) }
    LifecycleResumeEffect(Unit) {
        facts.value = readSetupFacts(ctx)
        onPauseOrDispose { }
    }
    return facts
}

private fun SetupItem.title(): Int = when (this) {
    SetupItem.NOTIFICATIONS -> R.string.setup_notifications_title
    SetupItem.MICROPHONE -> R.string.setup_microphone_title
    SetupItem.NEARBY_DEVICES -> R.string.bluetooth_ask_title
    SetupItem.BATTERY -> R.string.setup_battery_title
    SetupItem.PUSH -> R.string.push_heading
}

private fun SetupItem.body(): Int = when (this) {
    SetupItem.NOTIFICATIONS -> R.string.setup_notifications_body
    SetupItem.MICROPHONE -> R.string.setup_microphone_body
    SetupItem.NEARBY_DEVICES -> R.string.bluetooth_ask_body
    SetupItem.BATTERY -> R.string.setup_battery_body
    SetupItem.PUSH -> R.string.setup_push_body
}

/** What will not work without it, and where to allow it later: said on Not now and on a refusal. */
private fun SetupItem.later(): Int = when (this) {
    SetupItem.NOTIFICATIONS -> R.string.setup_notifications_later
    SetupItem.MICROPHONE -> R.string.setup_microphone_later
    SetupItem.NEARBY_DEVICES -> R.string.bluetooth_refused
    SetupItem.BATTERY -> R.string.setup_battery_later
    SetupItem.PUSH -> R.string.setup_push_later
}

/**
 * The setup after the first login: each thing Hermod needs from Android, one at a time, each
 * explained before anything is asked, so Android's own prompt never comes unexplained. Each step
 * has Not now, which says where to find it later; a step already allowed is not shown. Every step
 * passed, with Next or Not now, is kept, so nothing is asked again at launch.
 */
@Composable
fun SetupScreen() {
    val ctx = LocalContext.current
    val tell = LocalFeedback.current
    val facts = rememberSetupFacts()
    val seen = Phone.settings.collectAsState().value.setupSeen
    // The steps as they were on arriving, so one just allowed stays on screen to say so.
    val steps = remember { setupSteps(facts.value, seen) }
    val current = steps.firstOrNull { it.name !in seen }
    LaunchedEffect(current) {
        if (current == null) Phone.update(ctx) { it.copy(setupSeen = SetupItem.entries.map { i -> i.name }.toSet()) }
    }
    current ?: return
    val number = steps.indexOf(current) + 1
    val last = number == steps.size
    val title = stringResource(R.string.setup_title)
    val step = stringResource(R.string.setup_step, number, steps.size)
    val later = stringResource(current.later())
    fun leave() = Phone.update(ctx) { it.copy(setupSeen = it.setupSeen + current.name) }

    key(current) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()
                .semantics { paneTitle = "$title, $step" },
        ) {
            // Each step comes with the screen reader on its heading, as a new page would.
            val top = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                delay(300)
                runCatching { top.requestFocus() }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Heading(title, Modifier.padding(top = 24.dp).focusRequester(top).focusable(), style = MaterialTheme.typography.headlineSmall)
                Text(step)
                SetupCard(current, facts)
            }
            // Outside the scroll, so it is always on screen.
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (facts.value.has(current)) {
                    KitButton(
                        label = stringResource(if (last) R.string.setup_done else R.string.setup_next),
                        onClick = { leave() }, style = ButtonStyle.FILLED, large = true, modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    KitButton(
                        label = stringResource(R.string.setup_not_now),
                        onClick = { tell(later); leave() }, large = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Settings, Connection, Setup checklist: every step of the setup at once, each saying whether it
 * is allowed, with what asks for it when it is not.
 */
@Composable
fun SetupChecklist() {
    val facts = rememberSetupFacts()
    Text(stringResource(R.string.setup_checklist_about))
    SetupItem.entries.forEach { SetupCard(it, facts) }
}

/**
 * One step: its name, why Hermod wants it, whether it has it, and what asks for it. Nothing is
 * asked until its button is pressed. Once it is allowed the button goes, so the screen reader is
 * moved to the status that says so.
 */
@Composable
private fun SetupCard(item: SetupItem, facts: MutableState<SetupFacts>) {
    val ctx = LocalContext.current
    val tell = LocalFeedback.current
    val has = facts.value.has(item)
    val later = stringResource(item.later())
    // Once refused, Android may not ask again, so the button opens Hermod's settings instead.
    var refused by rememberSaveable(item) { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        facts.value = readSetupFacts(ctx)
        if (!ok) {
            refused = true
            tell(later)
        }
    }
    val status = rememberRefocus()
    var had by remember(item) { mutableStateOf(has) }
    LaunchedEffect(has) {
        if (has && !had) status.request()
        had = has
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(stringResource(item.title()), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(item.body()))
            Text(
                statusText(item, has),
                style = MaterialTheme.typography.labelLarge,
                color = if (has) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = status.target.focusable(),
            )
            when (item) {
                SetupItem.NOTIFICATIONS -> if (!has) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !refused) {
                        KitButton(label = stringResource(R.string.setup_notifications_allow), onClick = { ask.launch(Manifest.permission.POST_NOTIFICATIONS) })
                    } else {
                        KitButton(icon = Icons.Filled.Settings, label = stringResource(R.string.dnd_android_settings), onClick = {
                            runCatching {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        })
                    }
                }
                SetupItem.MICROPHONE -> if (!has) {
                    PermissionButton(refused, stringResource(R.string.setup_microphone_allow)) { ask.launch(Manifest.permission.RECORD_AUDIO) }
                }
                SetupItem.NEARBY_DEVICES -> if (!has) {
                    PermissionButton(refused, stringResource(R.string.bluetooth_allow)) { ask.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                }
                SetupItem.BATTERY -> BatterySteps(has)
                SetupItem.PUSH -> if (!has) PushStep { facts.value = readSetupFacts(ctx) }
            }
        }
    }
}

@Composable
private fun statusText(item: SetupItem, has: Boolean): String {
    val ctx = LocalContext.current
    if (item != SetupItem.PUSH) return stringResource(if (has) R.string.setup_allowed else R.string.setup_not_allowed)
    if (!has) return stringResource(R.string.setup_push_off)
    val name = Push.current(ctx)?.let { distributorName(ctx, it) }
    return if (name == null) stringResource(R.string.setup_push_on) else stringResource(R.string.setup_push_on_through, name)
}

/** Lets Android ask for a permission, or, once refused, opens Hermod's page in Android's settings. */
@Composable
private fun PermissionButton(refused: Boolean, label: String, onAsk: () -> Unit) {
    val ctx = LocalContext.current
    if (refused) KitButton(icon = Icons.Filled.Settings, label = stringResource(R.string.bluetooth_app_settings), onClick = { openAppSettings(ctx) })
    else KitButton(label = label, onClick = onAsk)
}

/**
 * Android's own prompt to run unrestricted, then the limits some phone makers add on top of
 * Android's, with dontkillmyapp.com's page for this phone's maker, as Heidrun has them.
 */
@Composable
private fun BatterySteps(has: Boolean) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    if (!has) KitButton(label = stringResource(R.string.menu_background_ask), onClick = { requestUnrestricted(ctx) })
    Text(stringResource(R.string.setup_battery_maker))
    KitButton(
        icon = Icons.AutoMirrored.Filled.OpenInNew,
        label = stringResource(R.string.setup_battery_tips),
        description = stringResource(R.string.setup_battery_tips_about),
        style = ButtonStyle.TEXT,
        onClick = { runCatching { uri.openUri(dontKillMyAppUrl()) } },
    )
}

/**
 * Push wake-up: with one push app, a button that turns it on through that app; with several, a
 * choice of app first; with none, what a push app is, and how to choose one.
 */
@Composable
private fun PushStep(onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    var distributors by remember { mutableStateOf(Push.distributors(ctx)) }
    LifecycleResumeEffect(Unit) {
        distributors = Push.distributors(ctx)
        onPauseOrDispose { }
    }
    if (distributors.isEmpty()) {
        Text(stringResource(R.string.setup_push_none))
        KitButton(
            icon = Icons.Filled.Download, label = stringResource(R.string.push_choose_one),
            onClick = { runCatching { uri.openUri("https://unifiedpush.org/users/distributors/") } },
        )
        return
    }
    var chosen by rememberSaveable { mutableStateOf(distributors.first()) }
    if (chosen !in distributors) chosen = distributors.first()
    if (distributors.size > 1) {
        ChoiceSetting(
            stringResource(R.string.push_distributor),
            distributors.map { Choice(it, distributorName(ctx, it)) },
            chosen,
            { chosen = it },
        )
    }
    KitButton(label = stringResource(R.string.setup_push_turn_on), onClick = {
        Push.setEnabled(ctx, true, chosen, Connection.state.value.pushKey)
        onChanged()
    })
}
