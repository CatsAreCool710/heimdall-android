// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

// Each sound's vibration comes from the engine with the sound, made with it by the same score, so
// what you feel follows what you hear: a note is a thud, a note higher or lower than the one
// before rises or falls, a long rising sweep rises slowly, and noise or a burst of data, as a
// radio's squelch tail or its digital squawk, spins. No two sounds of a style feel alike: the
// engine's generator checks it. A theme's sound has the vibration of the built-in sound it stands
// in for.
//
// Heidrun found on the owner's phone that clicks are too brief to feel, and are what TalkBack taps
// with on every move, and that 0.5 scaled down by strength vanishes: so no clicks, and nothing
// below 0.7.

/** How long each kind of pulse lasts, in ms, where the phone plays it as a plain vibration. */
private const val THUD_MS = 90L
private const val SWEEP_MS = 50L
private const val SLOW_RISE_MS = 120L
private const val SPIN_MS = 60L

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

/** How a pulse feels. */
internal enum class Felt { THUD, RISE, FALL, SLOW_RISE, SPIN }

/** Each sound's pulses, by name, from the engine, for the sound style in use. */
@Volatile
private var feels: Map<String, List<Pair<Int, Felt>>>? = null

private fun feels(): Map<String, List<Pair<Int, Felt>>> = feels ?: runCatching {
    uniffi.hermod_mobile.sounds().associate { s ->
        s.name to s.feel.map { pulse ->
            pulse.atMs.toInt() to when (pulse.feel) {
                uniffi.hermod_mobile.SoundFeel.THUD -> Felt.THUD
                uniffi.hermod_mobile.SoundFeel.RISE -> Felt.RISE
                uniffi.hermod_mobile.SoundFeel.FALL -> Felt.FALL
                uniffi.hermod_mobile.SoundFeel.SLOW_RISE -> Felt.SLOW_RISE
                uniffi.hermod_mobile.SoundFeel.SPIN -> Felt.SPIN
            }
        }
    }
}.getOrDefault(emptyMap()).also { feels = it }

/** Reads the vibrations again, after the sound style changes. */
internal fun forgetSoundFeels() {
    feels = null
}

/** The vibration for one of the engine's sounds, by name, or null for one with none. */
internal fun hapticPattern(sound: String, p: HapticPrimitives): List<Pulse>? =
    patternFromFeel(feels()[sound] ?: return null, level(sound), p)

/** The vibration of [pulses], each (ms from the sound's start, how it feels), at [level]. */
internal fun patternFromFeel(pulses: List<Pair<Int, Felt>>, level: Float, p: HapticPrimitives): List<Pulse>? {
    val kept = pulses.take(MAX_PULSES).ifEmpty { return null }
    return kept.mapIndexed { i, (at, felt) ->
        val (ms, primitive) = when (felt) {
            Felt.THUD -> THUD_MS to p.thud
            Felt.RISE -> SWEEP_MS to p.rise
            Felt.FALL -> SWEEP_MS to p.fall
            Felt.SLOW_RISE -> SLOW_RISE_MS to p.slowRise
            Felt.SPIN -> SPIN_MS to p.spin
        }
        val gap = kept.getOrNull(i + 1)?.let { maxOf(MIN_GAP_MS, (it.first - at) - ms) } ?: 0L
        Pulse(ms, level, gap, primitive)
    }
}
