// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings

import android.content.Context
import fail.terrible.dev.heimdall.audio.HeadsetMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Noise taken out of your voice: Heimdall's own (RNNoise, in the engine), the phone's, or none. */
enum class NoiseChoice { HEIMDALL, PHONE, NONE }

/** How vibrations are made, as Heidrun offers: the phone's effects, pulses, or on and off. */
enum class HapticKind { EFFECTS, PULSES, ON_OFF }

enum class HapticStrength { LOW, MEDIUM, HIGH }

/**
 * What this phone keeps for itself, apart from the engine's audio settings (audio.json): talking,
 * the headset button, Android's own sound effects, vibration, and away when idle.
 */
@Serializable
data class PhoneSettings(
    /** The microphone a turn uses; null for the one Android picks. */
    val inputDevice: fail.terrible.dev.heimdall.audio.SavedDevice? = null,
    /** Where voice plays when it plays as media; null for where Android sends it. */
    val outputDevice: fail.terrible.dev.heimdall.audio.SavedDevice? = null,
    /**
     * Keeps a Bluetooth headset in music quality: turns use the phone's own (or a wired)
     * microphone, opened as for speech recognition, and never the call link.
     */
    val bluetoothMedia: Boolean = false,
    /** Connects again after the phone restarts or Heimdall is updated, if a login is saved. */
    val startAfterRestart: Boolean = true,
    /** How incoming voice plays while Do Not Disturb would silence it on the loudspeaker. */
    val throughDnd: ThroughDnd = ThroughDnd.CALL,
    /** Notifications for messages, reactions, nudges and requests while Heimdall isn't in front. */
    val messageNotifications: Boolean = true,
    /** Where incoming voice plays: the loudspeaker (or a headset), or the earpiece. */
    val voiceOutput: fail.terrible.dev.heimdall.audio.VoiceOutput = fail.terrible.dev.heimdall.audio.VoiceOutput.SPEAKER,
    /** The talk button on screen: hold to talk, or press to start and press again to stop. */
    val pressToStart: Boolean = false,
    val headset: HeadsetMode = HeadsetMode.OFF,
    val noise: NoiseChoice = NoiseChoice.NONE,
    /** The voice call preset's echo canceller and automatic gain, through android.media.audiofx. */
    val echoCanceller: Boolean = true,
    val autoGain: Boolean = true,
    val haptics: Boolean = true,
    val hapticKind: HapticKind = HapticKind.EFFECTS,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val vibrateWhenSilent: Boolean = true,
    /** The sounds, by the engine's names, that vibrate no longer; each has its own switch. */
    val hapticsOff: Set<String> = emptySet(),
    /** Shown as away after the engine's away minutes with the screen off and no turn. */
    val awayWhenIdle: Boolean = false,
    // Accessibility, as Heidrun's: reading aloud, seeing, alerts without sound, and touch.
    /** Messages read aloud where a conversation does not choose for itself. */
    val readMessages: Boolean = true,
    val speakWith: SpeakWith = SpeakWith.SCREEN_READER,
    val readFrom: ReadFrom = ReadFrom.EVERY,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Atkinson Hyperlegible, drawn so I, l and 1 look different. */
    val readableFont: Boolean = false,
    /** Secondary text in the main text colour, not a fainter one. */
    val fullStrengthText: Boolean = false,
    val thickFocus: Boolean = false,
    /** Controls take touches over 56 dp instead of 48. */
    val largerTargets: Boolean = false,
    val keepScreenOn: Boolean = false,
    /** A coloured frame round the screen for a new message or voice turn, while Heimdall is open. */
    val flashScreen: Boolean = false,
    /** The camera light blinks twice for one. */
    val cameraLight: Boolean = false,
)

/** Who reads messages aloud: the screen reader, in its voice, or Android's text-to-speech. */
enum class SpeakWith { SCREEN_READER, TTS }

/** Which conversations are read aloud: the one open, or every one, saying where each is from. */
enum class ReadFrom { OPEN, EVERY }

/** [PhoneSettings], kept in shared preferences as one JSON value and watched as a flow. */
object Phone {
    private const val PREFS = "phone"
    private const val KEY = "settings"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val mutable = MutableStateFlow(PhoneSettings())
    private var loaded = false

    val settings: StateFlow<PhoneSettings> = mutable.asStateFlow()

    /** Forgets what was read, so a test reads them afresh. */
    @androidx.annotation.VisibleForTesting
    internal fun forget() {
        loaded = false
        mutable.value = PhoneSettings()
    }

    /** Reads them once; later calls do nothing. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        text?.let { runCatching { json.decodeFromString<PhoneSettings>(it) }.onSuccess { s -> mutable.value = s } }
        moveOldStores(context)
    }

    /**
     * Earlier versions kept the background choices and the voice output in stores of their own;
     * they are read into these settings once, and those stores removed.
     */
    private fun moveOldStores(context: Context) {
        val background = context.getSharedPreferences("background", Context.MODE_PRIVATE)
        val audio = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        if (background.all.isEmpty() && !audio.contains("voice_output")) return
        val old = mutable.value
        update(context) {
            it.copy(
                startAfterRestart = background.getBoolean("start_after_restart", old.startAfterRestart),
                messageNotifications = background.getBoolean("message_notifications", old.messageNotifications),
                throughDnd = background.getString("through_dnd", null)
                    ?.let { n -> ThroughDnd.entries.firstOrNull { d -> d.name == n } } ?: old.throughDnd,
                voiceOutput = audio.getString("voice_output", null)
                    ?.let { n -> fail.terrible.dev.heimdall.audio.VoiceOutput.entries.firstOrNull { o -> o.name == n } }
                    ?: old.voiceOutput,
            )
        }
        background.edit().clear().apply()
        audio.edit().remove("voice_output").apply()
    }

    fun update(context: Context, change: (PhoneSettings) -> PhoneSettings) {
        load(context)
        val next = change(mutable.value)
        mutable.value = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.encodeToString(next)).apply()
    }
}
