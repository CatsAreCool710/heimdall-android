// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings

import android.content.Context

/**
 * What voice on the loudspeaker plays as while Do Not Disturb silences media: nothing changes
 * ([FOLLOW], so it is silenced too), a call (never silenced; on a headset if one is connected),
 * an alarm (silenced only where alarms are), or accessibility (at the screen reader's volume,
 * never silenced). Android letting Heimdall through Do Not Disturb counts as wanting it heard.
 */
enum class ThroughDnd { FOLLOW, CALL, ALARM, ACCESSIBILITY }

/**
 * How Heimdall runs in the background, kept on this phone. Starting after a restart is on and
 * voice plays as a call through Do Not Disturb by default; the settings screen (step 8 of the Android plan) shows them.
 */
object Background {
    private const val PREFS = "background"
    private const val START_AFTER_RESTART = "start_after_restart"
    private const val THROUGH_DND = "through_dnd"
    private const val MESSAGE_NOTIFICATIONS = "message_notifications"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Connects again after the phone restarts or Heimdall is updated, if a login is saved. */
    fun startAfterRestart(context: Context): Boolean = prefs(context).getBoolean(START_AFTER_RESTART, true)

    fun setStartAfterRestart(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(START_AFTER_RESTART, on).apply()
    }

    /** How incoming voice plays while Do Not Disturb would silence it on the loudspeaker. */
    fun throughDnd(context: Context): ThroughDnd = runCatching {
        ThroughDnd.valueOf(prefs(context).getString(THROUGH_DND, null) ?: ThroughDnd.CALL.name)
    }.getOrDefault(ThroughDnd.CALL)

    /** Notifications for messages, reactions, nudges and requests while Heimdall isn't in front. */
    fun messageNotifications(context: Context): Boolean = prefs(context).getBoolean(MESSAGE_NOTIFICATIONS, true)

    fun setMessageNotifications(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(MESSAGE_NOTIFICATIONS, on).apply()
    }

    fun setThroughDnd(context: Context, choice: ThroughDnd) {
        prefs(context).edit().putString(THROUGH_DND, choice.name).apply()
    }
}
