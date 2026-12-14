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

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether Android lets Hermod run in the background without stopping it to save battery. */
fun isUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

/** [isUnrestricted], read again each time Hermod comes back on screen, as from Android's prompt. */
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
 * Asks Android to let Hermod run unrestricted in the background: the system's own prompt. Some
 * phones don't offer it, so those get the battery optimization list instead, to find Hermod there.
 */
@SuppressLint("BatteryLife") // A push-to-talk app holding a connection open: a use Play allows.
fun requestUnrestricted(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData("package:${context.packageName}".toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(direct) }.isFailure) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Makers dontkillmyapp.com has a page for, by the name Android reports. */
private val DONT_KILL_MY_APP_MAKERS = setOf(
    "samsung", "oneplus", "xiaomi", "huawei", "honor", "oppo", "vivo", "realme", "asus",
    "sony", "nokia", "motorola", "google", "lenovo", "meizu", "wiko", "htc", "blackview",
    "unihertz", "tecno", "infinix",
)

/**
 * dontkillmyapp.com's page for [maker], this phone's by default, which explains the battery
 * limits some makers add beyond Android's; its home page for others. The site's content is
 * CC BY; it is linked and named, not copied.
 */
fun dontKillMyAppUrl(maker: String = Build.MANUFACTURER.orEmpty()): String {
    val name = when (val m = maker.lowercase().trim()) {
        "redmi", "poco" -> "xiaomi"
        else -> m
    }
    return if (name in DONT_KILL_MY_APP_MAKERS) "https://dontkillmyapp.com/$name" else "https://dontkillmyapp.com/"
}
