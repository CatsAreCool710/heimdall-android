// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors
//
// After Heidrun's WebPushManager and HexPushService: the UnifiedPush connector registers with the
// distributor the person installed, makes the device's keys and decrypts what comes.

package fail.terrible.dev.heimdall.push

import android.content.Context
import android.content.Intent
import android.util.Log
import fail.terrible.dev.heimdall.KeepAliveService
import fail.terrible.dev.heimdall.engine.Connection
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/** Where pushes for this phone go, with the keys the server encrypts them to. */
data class PushSubscription(val endpoint: String, val p256dh: String, val auth: String)

/**
 * Waking by push, through a push app the person chose: never the platform's own. While the phone is not connected, the
 * server sends a push naming no one ("someone talked", "your inbox has something"); it wakes
 * Heimdall, which connects and plays what it missed.
 */
object Push {
    private const val TAG = "HeimdallPush"
    private const val PREFS = "push"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The distributors installed, by package name; none means push can't be offered. */
    fun distributors(context: Context): List<String> = runCatching { UnifiedPush.getDistributors(context) }.getOrDefault(emptyList())

    /** The distributor in use, if one was chosen and answered. */
    fun current(context: Context): String? = runCatching { UnifiedPush.getAckDistributor(context) }.getOrNull()

    /** Whether push was turned on here. */
    fun enabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    /**
     * Turns push on with [distributor], registering with the server's VAPID key [vapid] (from its
     * welcome), or off, unregistering.
     */
    fun setEnabled(context: Context, on: Boolean, distributor: String? = null, vapid: String? = null) {
        prefs(context).edit().putBoolean("enabled", on).apply()
        if (!on) {
            runCatching { UnifiedPush.unregister(context) }
            subscription(context)?.let { Connection.pushUnsubscribe() }
            prefs(context).edit().remove("endpoint").remove("p256dh").remove("auth").apply()
            return
        }
        val chosen = distributor ?: current(context) ?: distributors(context).singleOrNull() ?: return
        runCatching { UnifiedPush.saveDistributor(context, chosen) }
        // Without the server's key yet, registering waits for it to come ([keyCame]).
        val key = vapid ?: return
        prefs(context).edit().putString("vapid", key).apply()
        register(context, key)
    }

    /** Registers again, as after logging in with the server's [vapid] key. Does nothing while push is off. */
    fun register(context: Context, vapid: String?) {
        if (!enabled(context)) return
        runCatching { UnifiedPush.register(context, vapid = vapid) }.onFailure { Log.w(TAG, "register: $it") }
    }

    /**
     * The server's push key came: register with it when push is on and it differs from the one
     * registered with, as the distributor signs nothing but checks the key.
     */
    fun keyCame(context: Context, key: String?) {
        if (!enabled(context) || key == null) return
        if (prefs(context).getString("vapid", null) == key && subscription(context) != null) return
        prefs(context).edit().putString("vapid", key).apply()
        register(context, key)
    }

    fun subscription(context: Context): PushSubscription? {
        val p = prefs(context)
        return PushSubscription(
            p.getString("endpoint", null) ?: return null,
            p.getString("p256dh", null) ?: return null,
            p.getString("auth", null) ?: return null,
        )
    }

    internal fun store(context: Context, s: PushSubscription?) {
        val e = prefs(context).edit()
        if (s == null) e.remove("endpoint").remove("p256dh").remove("auth") else e.putString("endpoint", s.endpoint).putString("p256dh", s.p256dh).putString("auth", s.auth)
        e.apply()
    }
}

/** What the distributor tells Heimdall: a new endpoint, a push, or that registration ended. */
class HeimdallPushService : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        // Pushes must be encrypted; an endpoint with no keys can't be used.
        val keys = endpoint.pubKeySet ?: return
        val s = PushSubscription(endpoint.url, keys.pubKey, keys.auth)
        Push.store(applicationContext, s)
        Connection.pushSubscribe(s)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        // Only what decrypted with this phone's keys counts; the content names no one, so only
        // its arrival matters: connect, and what was missed comes.
        if (!message.decrypted) return
        Log.i("HeimdallPush", "woken by a push")
        runCatching {
            applicationContext.startForegroundService(
                Intent(applicationContext, KeepAliveService::class.java)
                    .setAction(KeepAliveService.ACTION_PUSH)
                    .putExtra(KeepAliveService.EXTRA_REASON, "push"),
            )
        }.onFailure {
            // Not dropped: Android would not let it connect from here, so ask the person to open it.
            Log.w("HeimdallPush", "the service would not start from a push: ${it.javaClass.simpleName}")
            runCatching { fail.terrible.dev.heimdall.Notifications.showOpenOnce(applicationContext) }
        }
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        Log.w("HeimdallPush", "registration failed: $reason")
    }

    override fun onUnregistered(instance: String) {
        Push.store(applicationContext, null)
        Connection.pushUnsubscribe()
    }
}
