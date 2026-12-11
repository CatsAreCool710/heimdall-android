// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

import android.app.NotificationManager
import android.content.Context
import fail.terrible.dev.heimdall.settings.Background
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
 *
 * [SPEAKER_AS_CALL] is never chosen: it is the loudspeaker while Do Not Disturb would silence
 * media and "Play through Do Not Disturb" is on. It plays as a call, which no mode silences, on
 * a headset if one is connected, else on the loudspeaker.
 */
enum class VoiceOutput {
    SPEAKER,
    EARPIECE,
    SPEAKER_AS_CALL,
    ;

    /** Whether it plays as a call (voice communication), as the engine opens the stream. */
    val call get() = this != SPEAKER

    /** The attributes for an AudioTrack and its focus request. */
    fun attributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (call) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** Routes to this output before playing; [end] undoes it. Returns what it did, for the log. */
    fun begin(audio: AudioManager): String {
        if (!call) return "loudspeaker (media)"
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        val devices = audio.availableCommunicationDevices
        val device = if (this == EARPIECE) {
            devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        } else {
            THROUGH_DND_ORDER.firstNotNullOfOrNull { type -> devices.firstOrNull { it.type == type } }
        }
        val routed = device != null && audio.setCommunicationDevice(device)
        return "${name.lowercase()} (call), device ${device?.type}, mode ${audio.mode}, routed $routed"
    }

    fun end(audio: AudioManager) {
        if (!call) return
        runCatching { audio.clearCommunicationDevice() }.onFailure { Log.w(TAG, "clearing the route: $it") }
        audio.mode = AudioManager.MODE_NORMAL
    }

    companion object {
        /** Where voice through Do Not Disturb goes: a headset first, as media would have, else the loudspeaker. */
        private val THROUGH_DND_ORDER = listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        )

        /**
         * The output for a turn now: the one chosen, or the loudspeaker as a call while Do Not
         * Disturb would silence media and the setting lets voice through.
         */
        fun forNow(context: Context): VoiceOutput {
            val chosen = saved(context)
            return if (chosen == SPEAKER && Background.playThroughDnd(context) && mediaSilenced(context)) SPEAKER_AS_CALL else chosen
        }

        /**
         * Whether Do Not Disturb silences media now: total silence and alarms only always do;
         * priority only does unless media is let through. A policy that can't be read counts as
         * silencing, so voice is heard.
         */
        fun mediaSilenced(context: Context): Boolean {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return false
            return when (nm.currentInterruptionFilter) {
                NotificationManager.INTERRUPTION_FILTER_ALL, NotificationManager.INTERRUPTION_FILTER_UNKNOWN -> false
                NotificationManager.INTERRUPTION_FILTER_PRIORITY -> runCatching {
                    nm.notificationPolicy.priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA == 0
                }.getOrDefault(true)
                else -> true
            }
        }

        private const val TAG = "HeimdallAudio"
        private const val PREFS = "audio"
        private const val KEY = "voice_output"

        fun saved(context: Context): VoiceOutput = runCatching {
            valueOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: SPEAKER.name)
        }.getOrDefault(SPEAKER).let { if (it == SPEAKER_AS_CALL) SPEAKER else it }

        fun save(context: Context, output: VoiceOutput) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, output.name).apply()
        }
    }
}
