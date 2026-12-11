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
)

/** [PhoneSettings], kept in shared preferences as one JSON value and watched as a flow. */
object Phone {
    private const val PREFS = "phone"
    private const val KEY = "settings"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val mutable = MutableStateFlow(PhoneSettings())
    private var loaded = false

    val settings: StateFlow<PhoneSettings> = mutable.asStateFlow()

    /** Reads them once; later calls do nothing. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        runCatching { json.decodeFromString<PhoneSettings>(text) }.onSuccess { mutable.value = it }
    }

    fun update(context: Context, change: (PhoneSettings) -> PhoneSettings) {
        load(context)
        val next = change(mutable.value)
        mutable.value = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.encodeToString(next)).apply()
    }
}
