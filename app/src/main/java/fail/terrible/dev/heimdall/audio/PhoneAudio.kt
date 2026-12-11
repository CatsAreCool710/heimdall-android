// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import uniffi.heimdall_mobile.AudioRouting
import uniffi.heimdall_mobile.OutputRoute

/**
 * The app's side of the engine's sound. The engine plays and records through AAudio itself; this
 * takes audio focus while it does, and routes to the chosen [VoiceOutput].
 *
 * Focus is transient and ducking, as for a short spoken message: music lowers while someone talks
 * and comes back after. The screen reader is not lowered: it plays as accessibility, which focus
 * does not touch, and voice plays as media speech beside it (or as a call, on the earpiece).
 *
 * Called on the engine's sound threads.
 */
class PhoneAudio(context: Context) : AudioRouting {
    private val context = context.applicationContext
    private val audio = context.getSystemService(AudioManager::class.java)
    private val lock = Any()
    private var playing = false
    private var recording = false
    /** The output in use while playing, so it is undone as it was done. */
    private var output: VoiceOutput? = null
    private var focus: AudioFocusRequest? = null

    override fun outputActive(active: Boolean) = synchronized(lock) {
        playing = active
        if (active) {
            val chosen = VoiceOutput.forNow(context)
            output = chosen
            Log.i(TAG, "playing: ${chosen.begin(audio)}")
        } else {
            output?.end(audio)
            output = null
        }
        updateFocus()
    }

    override fun inputActive(active: Boolean) = synchronized(lock) {
        recording = active
        updateFocus()
    }

    override fun outputRoute(): OutputRoute = synchronized(lock) {
        OutputRoute(usage = (output ?: VoiceOutput.forNow(context)).usage, deviceId = 0)
    }

    /** Holds focus while either plays or records, once. */
    private fun updateFocus() {
        val want = playing || recording
        val held = focus
        if (want && held == null) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes((output ?: VoiceOutput.forNow(context)).attributes())
                .build()
            val result = audio.requestAudioFocus(request)
            Log.i(TAG, "focus: ${if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) "granted" else "refused ($result)"}")
            focus = request
        } else if (!want && held != null) {
            audio.abandonAudioFocusRequest(held)
            focus = null
        }
    }

    private companion object {
        const val TAG = "HeimdallAudio"
    }
}
