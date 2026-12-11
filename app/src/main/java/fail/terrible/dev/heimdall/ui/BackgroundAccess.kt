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
import androidx.core.content.ContextCompat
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
