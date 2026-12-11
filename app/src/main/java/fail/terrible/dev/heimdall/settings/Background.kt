// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings

import android.content.Context

/**
 * How Heimdall runs in the background, kept on this phone. Both default to on; the settings
 * screen (step 8 of the Android plan) shows them.
 */
object Background {
    private const val PREFS = "background"
    private const val START_AFTER_RESTART = "start_after_restart"
    private const val THROUGH_DND = "play_through_dnd"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Connects again after the phone restarts or Heimdall is updated, if a login is saved. */
    fun startAfterRestart(context: Context): Boolean = prefs(context).getBoolean(START_AFTER_RESTART, true)

    fun setStartAfterRestart(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(START_AFTER_RESTART, on).apply()
    }

    /** Incoming voice is heard while Do Not Disturb would silence it on the loudspeaker. */
    fun playThroughDnd(context: Context): Boolean = prefs(context).getBoolean(THROUGH_DND, true)

    fun setPlayThroughDnd(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(THROUGH_DND, on).apply()
    }
}
