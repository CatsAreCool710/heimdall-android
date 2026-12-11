// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors
//
// The pattern of Heidrun's BootReceiver: start the foreground service inside the window
// BOOT_COMPLETED and MY_PACKAGE_REPLACED give, and take QUICKBOOT_POWERON, which any app can
// send, only shortly after the phone started.

package fail.terrible.dev.heimdall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            "android.intent.action.QUICKBOOT_POWERON" ->
                if (SystemClock.elapsedRealtime() > QUICKBOOT_WINDOW_MS) return
            else -> return
        }
        // For now only the voice test starts at boot; logging in after a restart comes with the
        // login screen.
        if (!VoiceTest.armed(context)) return
        Log.i(VoiceTest.TAG, "boot: ${intent.action}, starting the service")
        try {
            context.startForegroundService(
                Intent(context, KeepAliveService::class.java)
                    .setAction(KeepAliveService.ACTION_VOICE_TEST)
                    .putExtra(KeepAliveService.EXTRA_REASON, "boot (${intent.action})"),
            )
        } catch (e: Exception) {
            // A boot receiver must never throw; Heimdall starts when it is next opened.
            Log.w(VoiceTest.TAG, "boot: the service was refused: $e")
        }
    }

    private companion object {
        const val QUICKBOOT_WINDOW_MS = 10 * 60_000L
    }
}
