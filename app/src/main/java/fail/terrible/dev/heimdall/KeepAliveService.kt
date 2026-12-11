// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors
//
// The pattern of Heidrun's KeepAliveService: a specialUse foreground service, no permanent wake
// lock, a WifiLock, and if Android refuses the foreground start (as when it restarts a killed
// service by itself), stop rather than crash, and wait for the app to be opened.

package fail.terrible.dev.heimdall

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.util.Log
import androidx.core.app.RemoteInput
import androidx.core.app.ServiceCompat
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.ui.conversationName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the session while Heimdall is in the background, with its notification: what the
 * connection is doing and who you talk to, with Talk, Reply and Quit. It runs while a session
 * does, started by [Connection] as one starts; after a restart, [BootReceiver] starts it and it
 * logs in with the saved login.
 *
 * While a turn of yours is on, it is a microphone service as well, so the microphone keeps
 * working with the screen off. Android allows that only from something the person did: the app
 * on screen, or the notification's Talk.
 */
class KeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wifiLock: WifiManager.WifiLock? = null
    private var foreground = false
    /** Whether the microphone type was taken, so it is given back when the turn ends. */
    private var microphone = false
    private var following = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val reason = intent?.getStringExtra(EXTRA_REASON) ?: action ?: "restarted by Android"
        if (!foreground && !startForegroundOrStop(reason)) return START_NOT_STICKY
        when (action) {
            ACTION_STOP -> return stop()
            ACTION_VOICE_TEST -> {
                scope.launch(Dispatchers.Default) {
                    VoiceTest.play(applicationContext, reason)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_QUIT -> {
                // The session ends and the login stays: opening Heimdall connects again.
                Connection.logOut(forget = false)
                return stop()
            }
            ACTION_TALK -> talk()
            ACTION_REPLY -> reply(intent)
            ACTION_RESUME, null -> {
                // After a restart or an update, or restarted by Android: log in again with the
                // saved login, or stop if there is none.
                if (!Connection.resume(this)) return stop()
                // Android may keep voice silent after a restart until the app is opened once.
                if (action == ACTION_RESUME) Notifications.showOpenOnce(this)
            }
        }
        follow()
        return START_STICKY
    }

    /** Keeps the notification and the microphone type in step with the connection, once. */
    private fun follow() {
        if (following) return
        following = true
        scope.launch {
            Connection.state
                .map { Shown(it.phase, it.address, it.selected, it.talking, it.talkingTo) }
                .distinctUntilChanged()
                .collect { shown ->
                    val s = Connection.state.value
                    if (shown.phase == ConnectionState.Phase.LOGGED_OUT) {
                        stop()
                        return@collect
                    }
                    if (shown.talking != microphone) setMicrophone(shown.talking)
                    runCatching {
                        getSystemService(NotificationManager::class.java)
                            .notify(Notifications.ID_CONNECTION, Notifications.connection(this@KeepAliveService, s) { conversationName(s, it) })
                    }
                }
        }
    }

    /** What the notification shows, so it is posted again only when that changes. */
    private data class Shown(
        val phase: ConnectionState.Phase,
        val address: String,
        val selected: fail.terrible.dev.heimdall.engine.Target?,
        val talking: Boolean,
        val talkingTo: fail.terrible.dev.heimdall.engine.Target?,
    )

    /** The notification's Talk: starts a turn to the conversation chosen, or ends the one on. */
    private fun talk() {
        val s = Connection.state.value
        if (s.talking) {
            Connection.talkStop()
            return
        }
        val target = s.selected ?: return
        // The tap is the person's own action, so the microphone type is allowed now.
        setMicrophone(true)
        Connection.talkStart(target)
    }

    /** The notification's Reply: the text typed goes to the conversation chosen. */
    private fun reply(intent: Intent?) {
        val text = intent?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(Notifications.KEY_REPLY) }
            ?.toString()?.trim().orEmpty()
        val target = Connection.state.value.selected
        if (text.isNotEmpty() && target != null) Connection.sendMessage(target, text)
    }

    /**
     * Adds or drops the microphone type. Android refuses it when nothing the person did allows
     * it; the turn then goes on as far as the microphone is allowed, and that is logged.
     */
    private fun setMicrophone(on: Boolean) {
        val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
            (if (on) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        val s = Connection.state.value
        runCatching {
            ServiceCompat.startForeground(
                this, Notifications.ID_CONNECTION,
                Notifications.connection(this, s) { conversationName(s, it) }, type,
            )
            microphone = on
        }.onFailure { Log.w(TAG, "the microphone type was refused: $it") }
    }

    private fun startForegroundOrStop(reason: String): Boolean {
        val started = runCatching {
            ServiceCompat.startForeground(
                this,
                Notifications.ID_CONNECTION,
                Notifications.connection(this, getString(R.string.notification_connecting)),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        }
        started.exceptionOrNull()?.let { Log.w(TAG, "foreground start refused ($reason): $it") }
        if (started.isFailure) {
            stopSelf()
            return false
        }
        foreground = true
        Log.i(TAG, "foreground service started: $reason")
        runCatching {
            val wifi = applicationContext.getSystemService(WifiManager::class.java)
            @Suppress("DEPRECATION")
            wifiLock = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL, "Heimdall:connection").apply { acquire() }
        }
        return true
    }

    private fun stop(): Int {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        wifiLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "HeimdallService"
        const val ACTION_VOICE_TEST = "fail.terrible.dev.heimdall.action.VOICE_TEST"
        const val ACTION_STOP = "fail.terrible.dev.heimdall.action.STOP"
        /** Shows the session that has started, from the app on screen. */
        const val ACTION_SHOW = "fail.terrible.dev.heimdall.action.SHOW"
        /** After a restart or an update: log in with the saved login. */
        const val ACTION_RESUME = "fail.terrible.dev.heimdall.action.RESUME"
        const val ACTION_TALK = "fail.terrible.dev.heimdall.action.TALK"
        const val ACTION_REPLY = "fail.terrible.dev.heimdall.action.REPLY"
        const val ACTION_QUIT = "fail.terrible.dev.heimdall.action.QUIT"
        const val EXTRA_REASON = "reason"

        /**
         * Starts the service for a session that has started, if it isn't running. Android allows
         * it while Heimdall is on screen; from the background it may refuse, which is fine: the
         * session still runs while the app does.
         */
        fun show(context: Context) {
            runCatching {
                context.startForegroundService(
                    Intent(context, KeepAliveService::class.java).setAction(ACTION_SHOW).putExtra(EXTRA_REASON, "session started"),
                )
            }.onFailure { Log.w(TAG, "the service was refused: $it") }
        }
    }
}
