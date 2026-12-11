// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

import android.app.NotificationManager
import android.content.Context
import fail.terrible.dev.heimdall.settings.Background
import fail.terrible.dev.heimdall.settings.ThroughDnd
import uniffi.heimdall_mobile.VoiceUsage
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
 * The ones after those are never chosen: they are the loudspeaker while Do Not Disturb would
 * silence media, as [ThroughDnd] says to play it: as a call (on a headset if one is connected,
 * else the loudspeaker), an alarm, or accessibility.
 */
enum class VoiceOutput(val usage: VoiceUsage) {
    SPEAKER(VoiceUsage.MEDIA),
    EARPIECE(VoiceUsage.CALL),
    SPEAKER_AS_CALL(VoiceUsage.CALL),
    SPEAKER_AS_ALARM(VoiceUsage.ALARM),
    SPEAKER_AS_ACCESSIBILITY(VoiceUsage.ACCESSIBILITY),
    ;

    /** Whether it plays as a call, routed in communication mode. */
    val call get() = usage == VoiceUsage.CALL

    /** The attributes for an AudioTrack and its focus request. */
    fun attributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(
            when (usage) {
                VoiceUsage.MEDIA -> AudioAttributes.USAGE_MEDIA
                VoiceUsage.CALL -> AudioAttributes.USAGE_VOICE_COMMUNICATION
                VoiceUsage.ALARM -> AudioAttributes.USAGE_ALARM
                VoiceUsage.ACCESSIBILITY -> AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
            },
        )
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** The device a call plays on, or null when it plays as media, wherever Android sends it. */
    fun device(audio: AudioManager): AudioDeviceInfo? {
        if (!call) return null
        val devices = audio.availableCommunicationDevices
        return if (this == EARPIECE) {
            devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        } else {
            THROUGH_DND_ORDER.firstNotNullOfOrNull { type -> devices.firstOrNull { it.type == type } }
        }
    }

    /** Routes to this output on its own, as the voice test plays; [end] undoes it. Returns what it did. */
    fun begin(audio: AudioManager): String {
        if (!call) return "loudspeaker (${usage.name.lowercase()})"
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        val device = device(audio)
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
         * The output for a turn now: the one chosen, or while Do Not Disturb would silence media
         * on the loudspeaker, as [ThroughDnd] says. Android letting Heimdall through Do Not
         * Disturb (a channel of its allowed, as One UI's app exceptions do) counts as wanting it
         * heard: as a call, if the setting follows Do Not Disturb.
         */
        fun forNow(context: Context): VoiceOutput {
            val chosen = saved(context)
            if (chosen != SPEAKER || !mediaSilenced(context)) return chosen
            val through = Background.throughDnd(context).let {
                if (it == ThroughDnd.FOLLOW && allowedThroughDnd(context)) ThroughDnd.CALL else it
            }
            return when (through) {
                ThroughDnd.FOLLOW -> SPEAKER
                ThroughDnd.CALL -> SPEAKER_AS_CALL
                ThroughDnd.ALARM -> SPEAKER_AS_ALARM
                ThroughDnd.ACCESSIBILITY -> SPEAKER_AS_ACCESSIBILITY
            }
        }

        /** Whether the person let Heimdall through Do Not Disturb in Android's own settings, as Heidrun reads it. */
        fun allowedThroughDnd(context: Context): Boolean = runCatching {
            context.getSystemService(NotificationManager::class.java).notificationChannels.any { it.canBypassDnd() }
        }.getOrDefault(false)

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
        }.getOrDefault(SPEAKER).let { if (it == EARPIECE) it else SPEAKER }

        fun save(context: Context, output: VoiceOutput) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, output.name).apply()
        }
    }
}
