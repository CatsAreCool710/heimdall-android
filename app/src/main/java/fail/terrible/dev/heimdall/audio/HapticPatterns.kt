// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

// Each sound's vibration is written from its notes, as the engine makes the sound from them, so
// what you feel follows what you hear: each of Heimdall's notes is a tone, felt as a thud, as
// Heidrun's tones are, and a note higher or lower than the one before rises or falls. Heidrun
// makes its vibrations the same way from its own sounds. A theme's sound has the vibration of the
// built-in sound it stands in for.
//
// Heidrun found on the owner's phone that clicks are too brief to feel, and are what TalkBack taps
// with on every move, and that 0.5 scaled down by strength vanishes: so no clicks, and nothing
// below 0.7.

/** How long each kind of pulse lasts, in ms, where the phone plays it as a plain vibration. */
private const val THUD_MS = 90L
private const val SWEEP_MS = 50L

/** Notes closer than this are felt as one pulse. */
private const val MERGE_MS = 40

/** The shortest pause kept between pulses, and the most pulses a sound has. */
private const val MIN_GAP_MS = 40L
private const val MAX_PULSES = 4

/**
 * How strongly each sound is felt: your turn starting and ending, and being refused or cut off, at
 * full strength, as with the phone in a pocket they say when to speak and when to stop; the rest
 * at 0.7, the least Heidrun found can be felt once strength scales it.
 */
private fun level(sound: String): Float = when (sound) {
    "granted", "own_end", "busy", "cut_off", "incoming_start", "time_warning", "invitation", "announcement" -> 1f
    else -> 0.7f
}

/** Each sound's notes, by name, from the engine: (pitch in Hz, 0 for a gap; length in ms). */
private val notes: Map<String, List<Pair<Float, Int>>> by lazy {
    runCatching {
        uniffi.heimdall_mobile.sounds().associate { s -> s.name to s.notes.map { it.hz to it.ms.toInt() } }
    }.getOrDefault(emptyMap())
}

/** The vibration for one of the engine's sounds, by name, or null for one with no notes. */
internal fun hapticPattern(sound: String, p: HapticPrimitives): List<Pulse>? =
    patternFromNotes(notes[sound] ?: return null, level(sound), p)

/** A pulse per note, at the time it starts: its kind, in ms from the sound's start. */
private data class Felt(val at: Int, val kind: Kind)

private enum class Kind { THUD, RISE, FALL }

/** The vibration [notes] make, at [level]; null with no notes. */
internal fun patternFromNotes(notes: List<Pair<Float, Int>>, level: Float, p: HapticPrimitives): List<Pulse>? {
    val felt = mutableListOf<Felt>()
    var at = 0
    var pitch: Float? = null
    for ((hz, ms) in notes) {
        if (hz > 0f) {
            val last = pitch
            val kind = when {
                last != null && hz > last * 1.02f -> Kind.RISE
                last != null && hz < last / 1.02f -> Kind.FALL
                else -> Kind.THUD
            }
            pitch = hz
            if (felt.isEmpty() || at - felt.last().at >= MERGE_MS) felt += Felt(at, kind)
        }
        at += ms
    }
    val kept = felt.take(MAX_PULSES).ifEmpty { return null }
    return kept.mapIndexed { i, f ->
        val (ms, primitive) = when (f.kind) {
            Kind.THUD -> THUD_MS to p.thud
            Kind.RISE -> SWEEP_MS to p.rise
            Kind.FALL -> SWEEP_MS to p.fall
        }
        val gap = kept.getOrNull(i + 1)?.let { maxOf(MIN_GAP_MS, (it.at - f.at) - ms) } ?: 0L
        Pulse(ms, level, gap, primitive)
    }
}
