// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors
//
// The pattern of Heidrun's KeepAliveService: a specialUse foreground service, no permanent wake
// lock, a WifiLock, and if Android refuses the foreground start (as when it restarts a killed
// service by itself), stop rather than crash, and wait for the app to be opened.

package fail.terrible.dev.heimdall

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class KeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wifiLock: WifiManager.WifiLock? = null
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val reason = intent?.getStringExtra(EXTRA_REASON) ?: "restarted by Android"
        if (!foreground && !startForegroundOrStop(reason)) return START_NOT_STICKY
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_VOICE_TEST) {
            scope.launch {
                VoiceTest.play(applicationContext, reason)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundOrStop(reason: String): Boolean {
        val started = runCatching {
            ServiceCompat.startForeground(
                this,
                Notifications.ID_CONNECTION,
                Notifications.connection(this, getString(R.string.notification_voice_test)),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        }
        started.exceptionOrNull()?.let { Log.w(VoiceTest.TAG, "foreground start refused ($reason): $it") }
        if (started.isFailure) {
            stopSelf()
            return false
        }
        foreground = true
        Log.i(VoiceTest.TAG, "foreground service started: $reason")
        runCatching {
            val wifi = applicationContext.getSystemService(WifiManager::class.java)
            @Suppress("DEPRECATION")
            wifiLock = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL, "Heimdall:connection").apply { acquire() }
        }
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        wifiLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_VOICE_TEST = "fail.terrible.dev.heimdall.action.VOICE_TEST"
        const val ACTION_STOP = "fail.terrible.dev.heimdall.action.STOP"
        const val EXTRA_REASON = "reason"
    }
}
