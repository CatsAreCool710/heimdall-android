// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** RNNoise's strength, in the engine: off, or low, medium or high. */
@Serializable
enum class EngineNoise { @SerialName("off") OFF, @SerialName("low") LOW, @SerialName("medium") MEDIUM, @SerialName("high") HIGH }

/** What other conversations' voices do while you talk. */
@Serializable
enum class WhileTalking { @SerialName("play") PLAY, @SerialName("quieter") QUIETER, @SerialName("silent") SILENT }

/** The parts of the engine's audio settings (audio.json) this phone shows. Others are kept as they are. */
@Serializable
data class EngineAudioSettings(
    @SerialName("hear_yourself") val hearYourself: Boolean = false,
    @SerialName("noise_suppression") val noise: EngineNoise = EngineNoise.OFF,
    @SerialName("while_talking") val whileTalking: WhileTalking = WhileTalking.QUIETER,
    @SerialName("sounds_off") val soundsOff: Set<String> = emptySet(),
    @SerialName("sounds_volume") val soundsVolume: Int = 50,
    @SerialName("away_minutes") val awayMinutes: Int = 10,
    @SerialName("sync_volumes") val syncVolumes: Boolean = true,
    @SerialName("low_data") val lowData: Boolean = false,
)

/**
 * The engine's audio settings, read through heimdall-mobile and changed a key at a time, so
 * what this phone doesn't show (volumes per conversation) stays as it is.
 */
object EngineAudio {
    private const val TAG = "HeimdallSettings"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutable = MutableStateFlow(EngineAudioSettings())
    val settings: StateFlow<EngineAudioSettings> = mutable.asStateFlow()

    fun load() {
        runCatching { json.decodeFromString<EngineAudioSettings>(uniffi.heimdall_mobile.audioSettings()) }
            .onSuccess { mutable.value = it }
            .onFailure { Log.w(TAG, "audio settings would not read: $it") }
    }

    /** Changes them as [change] says, and keeps the keys that changed. */
    fun update(change: (EngineAudioSettings) -> EngineAudioSettings) {
        val before = json.encodeToJsonElement(EngineAudioSettings.serializer(), mutable.value) as JsonObject
        val next = change(mutable.value)
        val after = json.encodeToJsonElement(EngineAudioSettings.serializer(), next) as JsonObject
        val patch = JsonObject(after.filter { (k, v): Map.Entry<String, JsonElement> -> before[k] != v })
        if (patch.isEmpty()) return
        val problem = uniffi.heimdall_mobile.updateAudioSettings(patch.toString())
        if (problem != null) {
            Log.w(TAG, "audio settings not changed: $problem")
            return
        }
        mutable.value = next
    }
}
