// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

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
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.audio.VoiceOutput
import fail.terrible.dev.heimdall.settings.Background
import fail.terrible.dev.heimdall.settings.ThroughDnd
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.ChoiceDialog
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.RadioGroup
import fail.terrible.dev.heimdall.ui.kit.SwitchRow
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether Android lets Heimdall run in the background without stopping it to save battery. */
fun isUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

/** [isUnrestricted], read again each time Heimdall comes back on screen, as from the prompt. */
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
 * Asks Android to let Heimdall run unrestricted in the background: the system's own "Let app
 * always run in the background?" prompt. Phones that don't offer it get the battery optimisation
 * list, to find Heimdall there. As Heidrun asks.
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

/**
 * How voice plays while Do Not Disturb would silence it on the loudspeaker ([ThroughDnd]), and
 * whether Android itself lets Heimdall through, with a way to Android's notification settings for
 * Heimdall, where it can be let through.
 */
@Composable
fun ThroughDndDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var choice by remember { mutableStateOf(Background.throughDnd(ctx)) }
    val allowed = VoiceOutput.allowedThroughDnd(ctx)
    ChoiceDialog(
        title = stringResource(R.string.dnd_title),
        onDismiss = onClose,
        choices = emptyList(),
        dismissLabel = stringResource(R.string.close),
    ) {
        Text(stringResource(R.string.dnd_intro))
        RadioGroup(
            listOf(
                Choice(ThroughDnd.CALL, stringResource(R.string.dnd_call), stringResource(R.string.dnd_call_about)),
                Choice(ThroughDnd.ALARM, stringResource(R.string.dnd_alarm), stringResource(R.string.dnd_alarm_about)),
                Choice(ThroughDnd.ACCESSIBILITY, stringResource(R.string.dnd_accessibility), stringResource(R.string.dnd_accessibility_about)),
                Choice(ThroughDnd.FOLLOW, stringResource(R.string.dnd_follow), stringResource(R.string.dnd_follow_about)),
            ),
            choice,
            { choice = it; Background.setThroughDnd(ctx, it) },
        )
        Text(stringResource(if (allowed) R.string.dnd_android_allows else R.string.dnd_android_not))
        KitButton(
            label = stringResource(R.string.dnd_android_settings),
            onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                    )
                }
            },
            style = ButtonStyle.OUTLINED,
        )
    }
}

/**
 * Notifications, under their own heading: those for messages and requests while Heimdall isn't on
 * screen, and a way to Android's notification settings for Heimdall (sounds, Do Not Disturb).
 */
@Composable
fun NotificationsDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var messages by remember { mutableStateOf(Background.messageNotifications(ctx)) }
    ChoiceDialog(
        title = stringResource(R.string.notifications_title),
        onDismiss = onClose,
        choices = emptyList(),
        dismissLabel = stringResource(R.string.close),
    ) {
        SwitchRow(
            label = stringResource(R.string.notifications_messages),
            checked = messages,
            onCheckedChange = { messages = it; Background.setMessageNotifications(ctx, it) },
            description = stringResource(R.string.notifications_messages_about),
        )
        KitButton(
            label = stringResource(R.string.dnd_android_settings),
            onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                    )
                }
            },
            style = ButtonStyle.OUTLINED,
        )
    }
}
