// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import fail.terrible.dev.hermod.settings.Phone
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.Target

object Notifications {
    const val CHANNEL_CONNECTION = "connection"
    /** Things to act on, such as opening the app once after a restart. */
    const val CHANNEL_ATTENTION = "attention"
    const val ID_CONNECTION = 1
    const val ID_OPEN_ONCE = 2
    const val CHANNEL_MESSAGES = "messages"

    /** Whether Hermod is on screen; notifications for messages wait for it not to be. */
    @Volatile var shown = false

    /** Each message notification its own, so none replaces another. */
    private val nextId = java.util.concurrent.atomic.AtomicInteger(100)
    /** The text typed in the notification's Reply. */
    const val KEY_REPLY = "reply"
    const val EXTRA_TARGET = "target"

    /** Stable request codes, one per purpose: some phone makers' builds limit PendingIntent creation. */
    private const val REQUEST_OPEN = 1
    private const val REQUEST_TALK = 2
    private const val REQUEST_REPLY = 3
    private const val REQUEST_QUIT = 4

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Silent: Hermod plays its own sounds, so nothing sounds twice.
        val connection = NotificationChannel(
            CHANNEL_CONNECTION,
            context.getString(R.string.channel_connection),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_connection_description)
            setSound(null, null)
        }
        val attention = NotificationChannel(
            CHANNEL_ATTENTION,
            context.getString(R.string.channel_attention),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_attention_description)
        }
        val messages = NotificationChannel(
            CHANNEL_MESSAGES,
            context.getString(R.string.channel_messages),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_messages_description)
        }
        manager.createNotificationChannels(listOf(connection, attention, messages))
    }

    /** A plain one, for the voice test and while the service starts. */
    fun connection(context: Context, text: String): Notification =
        base(context).setContentText(text).build()

    /**
     * The service's notification, from the connection: what it is doing, and who you are talking
     * to or would talk to. With a conversation chosen, Talk (or Stop talking) and Reply act on it;
     * Quit ends the session, keeping the login.
     */
    fun connection(context: Context, s: ConnectionState, name: (Target) -> String): Notification {
        val chosen = s.held ?: s.selected
        val target = s.talkingTo ?: s.requestedTalk ?: chosen
        val text = when (s.phase) {
            ConnectionState.Phase.CONNECTING -> context.getString(R.string.notification_connecting)
            ConnectionState.Phase.RECONNECTING -> context.getString(R.string.notification_reconnecting)
            ConnectionState.Phase.SECOND_FACTOR -> context.getString(R.string.notification_second_factor)
            else -> when {
                s.talking && target != null -> context.getString(R.string.notification_talking_to, name(target))
                s.requestedTalk != null -> context.getString(R.string.talk_wait_for, name(s.requestedTalk))
                target != null -> context.getString(R.string.notification_ready_for, name(target))
                else -> context.getString(R.string.notification_connected)
            }
        }
        val b = base(context).setContentText(text).setSubText(s.address.takeIf { it.isNotEmpty() })
        if (s.phase == ConnectionState.Phase.CONNECTED && target != null) {
            val talkLabel = when {
                s.requestedTalk != null -> context.getString(R.string.cancel_turn)
                s.talking -> context.getString(R.string.notification_stop_talking)
                else -> context.getString(R.string.notification_talk_to, name(target))
            }
            service(context, REQUEST_TALK, KeepAliveService.ACTION_TALK)?.let { b.addAction(0, talkLabel, it) }
            // Mutable: the text typed is added to it.
            safePi {
                PendingIntent.getService(
                    context, REQUEST_REPLY,
                    // The conversation the reply is for goes with it, not whatever is chosen when it comes.
                    Intent(context, KeepAliveService::class.java).setAction(KeepAliveService.ACTION_REPLY)
                        .putExtra(EXTRA_TARGET, target.toJson()),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            }?.let { pi ->
                val label = context.getString(R.string.notification_reply_to, name(target))
                val input = RemoteInput.Builder(KEY_REPLY).setLabel(label).build()
                // Unlocked first: a reply sent from the lock screen speaks for you.
                b.addAction(
                    NotificationCompat.Action.Builder(0, context.getString(R.string.reply), pi)
                        .addRemoteInput(input).setAuthenticationRequired(true).build(),
                )
            }
        }
        service(context, REQUEST_QUIT, KeepAliveService.ACTION_QUIT)?.let { b.addAction(0, context.getString(R.string.notification_quit), it) }
        return b.build()
    }

    /**
     * After a restart, Android may keep incoming voice silent until Hermod is opened once; this
     * asks for that. It goes when the app is opened.
     */
    fun showOpenOnce(context: Context) {
        val n = NotificationCompat.Builder(context, CHANNEL_ATTENTION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_open_once_title))
            .setContentText(context.getString(R.string.notification_open_once))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.notification_open_once)))
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(ID_OPEN_ONCE, n) }
    }

    fun cancelOpenOnce(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(ID_OPEN_ONCE)
    }

    /**
     * A message from someone, a reaction to yours, a nudge, a contact request or an invitation,
     * as the engine says (never for a muted conversation, nor while you are busy). Posted only
     * while Hermod isn't on screen, and only with "Notifications for messages" on.
     */
    fun notify(context: Context, title: String, body: String) {
        if (shown || !Phone.also { it.load(context) }.settings.value.messageNotifications) return
        val n = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(nextId.getAndIncrement(), n) }
    }

    /** Opened: the message notifications have been seen. */
    fun cancelMessages(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        runCatching {
            manager.activeNotifications.filter { it.notification.channelId == CHANNEL_MESSAGES }.forEach { manager.cancel(it.id) }
        }
    }

    private fun base(context: Context): NotificationCompat.Builder =
        NotificationCompat.Builder(context, CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setOngoing(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context))

    private fun openApp(context: Context): PendingIntent? = safePi {
        PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun service(context: Context, request: Int, action: String): PendingIntent? = safePi {
        PendingIntent.getService(
            context, request,
            Intent(context, KeepAliveService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /**
     * Some phone makers' builds throw a SecurityException when PendingIntents are made often: a
     * notification without its action beats a crash. The pattern of Heidrun's helper of the same
     * name.
     */
    private inline fun safePi(make: () -> PendingIntent): PendingIntent? =
        try {
            make()
        } catch (_: SecurityException) {
            null
        }
}
