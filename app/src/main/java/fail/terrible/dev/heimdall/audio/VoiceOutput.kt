// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.util.Log

/**
 * Where incoming voice plays, as other push-to-talk apps offer: the loudspeaker by default, as a
 * walkie-talkie is held, or the earpiece, held to the ear as in a call.
 *
 * The loudspeaker plays as media (usage media, normal audio mode), so a wired or Bluetooth headset
 * that is connected takes it as it takes music. The earpiece plays as a call (usage voice
 * communication, communication mode, the built-in earpiece as the communication device), as
 * voice communication alone would route.
 */
enum class VoiceOutput {
    SPEAKER,
    EARPIECE,
    ;

    /** The attributes for an AudioTrack and its focus request. */
    fun attributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (this == EARPIECE) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** Routes to this output before playing; [end] undoes it. Returns what it did, for the log. */
    fun begin(audio: AudioManager): String {
        if (this != EARPIECE) return "loudspeaker (media)"
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        val earpiece = audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        val routed = earpiece != null && audio.setCommunicationDevice(earpiece)
        return "earpiece (call), mode ${audio.mode}, routed $routed"
    }

    fun end(audio: AudioManager) {
        if (this != EARPIECE) return
        runCatching { audio.clearCommunicationDevice() }.onFailure { Log.w(TAG, "clearing the route: $it") }
        audio.mode = AudioManager.MODE_NORMAL
    }

    companion object {
        private const val TAG = "HeimdallAudio"
        private const val PREFS = "audio"
        private const val KEY = "voice_output"

        fun saved(context: Context): VoiceOutput = runCatching {
            valueOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: SPEAKER.name)
        }.getOrDefault(SPEAKER)

        fun save(context: Context, output: VoiceOutput) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, output.name).apply()
        }
    }
}
