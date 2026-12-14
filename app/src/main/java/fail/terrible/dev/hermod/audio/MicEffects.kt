// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import fail.terrible.dev.hermod.settings.NoiseChoice
import fail.terrible.dev.hermod.settings.PhoneSettings

/**
 * Android's own effects on the microphone (android.media.audiofx), on the audio session the
 * engine's microphone stream opened with: the phone's noise suppressor (only when it is the noise
 * suppression chosen, never with Hermod's), and the echo canceller and automatic gain, each as
 * its switch says. The voice call preset turns them on; these set each one as chosen.
 */
class MicEffects {
    private val held = mutableListOf<AudioEffect>()

    /** Sets the effects for the microphone stream's [session], as [settings] say. */
    fun apply(session: Int, settings: PhoneSettings) {
        release()
        set("noise suppressor", NoiseSuppressor.isAvailable(), settings.noise == NoiseChoice.PHONE) { NoiseSuppressor.create(session) }
        set("echo canceller", AcousticEchoCanceler.isAvailable(), settings.echoCanceller) { AcousticEchoCanceler.create(session) }
        set("automatic gain", AutomaticGainControl.isAvailable(), settings.autoGain) { AutomaticGainControl.create(session) }
    }

    private fun set(name: String, available: Boolean, on: Boolean, create: () -> AudioEffect?) {
        if (!available) return
        runCatching {
            val effect = create() ?: return
            effect.enabled = on
            held += effect
            Log.i(TAG, "$name ${if (effect.enabled) "on" else "off"}")
        }.onFailure { Log.w(TAG, "$name: $it") }
    }

    fun release() {
        held.forEach { runCatching { it.release() } }
        held.clear()
    }

    companion object {
        private const val TAG = "HermodAudio"

        /** Whether this phone has its own noise suppressor to offer. */
        fun phoneSuppressor(): Boolean = NoiseSuppressor.isAvailable()
        fun phoneEchoCanceller(): Boolean = AcousticEchoCanceler.isAvailable()
        fun phoneAutoGain(): Boolean = AutomaticGainControl.isAvailable()
    }
}
