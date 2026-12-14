// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityManager
import fail.terrible.dev.hermod.settings.Phone

/** Vibrates for the engine's sounds as they play, and for trying one in the settings, as chosen. */
object Haptics {
    @Volatile private var haptics: AppHaptics? = null

    private fun of(context: Context) = haptics ?: AppHaptics(context).also { haptics = it }

    /** The engine played (or would have played) sound [name]. */
    fun sound(context: Context, name: String) {
        val s = Phone.settings.value
        if (!s.haptics || name in s.hapticsOff) return
        feel(context, name)
    }

    /**
     * Vibrates [name]'s pattern as the settings say, whether or not vibration is on, for Feel. A
     * screen reader vibrates as the button is activated, and a new vibration cuts off the one
     * playing, so with one on it waits for that tap to finish, as Heidrun's does.
     */
    fun feel(context: Context, name: String) {
        val s = Phone.settings.value
        val reader = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        val app = context.applicationContext
        Handler(Looper.getMainLooper()).postDelayed(
            { of(app).play(name, s.hapticKind, s.hapticStrength, whenSilent = true) },
            if (reader) READER_TAP_MS else 0L,
        )
    }

    /** How long a screen reader's own tap lasts, which Feel waits for. */
    private const val READER_TAP_MS = 350L
}
