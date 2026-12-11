// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

import android.content.Context
import fail.terrible.dev.heimdall.settings.Phone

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

    /** Vibrates [name]'s pattern as the settings say, whether or not vibration is on. */
    fun feel(context: Context, name: String) {
        val s = Phone.settings.value
        of(context).play(name, s.hapticKind, s.hapticStrength, s.vibrateWhenSilent)
    }
}
