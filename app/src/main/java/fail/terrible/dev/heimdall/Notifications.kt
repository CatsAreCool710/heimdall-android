// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

object Notifications {
    const val CHANNEL_CONNECTION = "connection"
    const val ID_CONNECTION = 1

    /** Stable request codes, one per purpose: some Samsung builds limit PendingIntent creation. */
    private const val REQUEST_OPEN = 1

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Silent: Heimdall plays its own sounds, so nothing sounds twice.
        val connection = NotificationChannel(
            CHANNEL_CONNECTION,
            context.getString(R.string.channel_connection),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_connection_description)
            setSound(null, null)
        }
        manager.createNotificationChannel(connection)
    }

    fun connection(context: Context, text: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(
                safePi {
                    PendingIntent.getActivity(
                        context,
                        REQUEST_OPEN,
                        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                },
            )
            .build()

    /**
     * Some Samsung builds throw a SecurityException when PendingIntents are made often: a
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
