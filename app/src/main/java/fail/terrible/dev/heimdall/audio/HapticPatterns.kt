// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.audio

/**
 * The vibration for each of the engine's sounds, by its name (heimdall-core's `Tone::name`), or
 * null for one with none. Each takes the pattern of Heidrun's nearest sound, so they feel alike in
 * both apps: rising for something starting or arriving, falling for it ending, thuds for trouble.
 * The talk ones are the strongest, as with the phone in a pocket they say when to speak.
 */
internal fun hapticPattern(sound: String, p: HapticPrimitives): List<Pulse>? = when (sound) {
    // You can talk: Heidrun's Connected, at full strength.
    "granted" -> listOf(Pulse(90, 1f, 40, p.thud), Pulse(50, 1f, 50, p.rise), Pulse(50, 1f, 0, p.rise))
    // You stop talking: Heidrun's own message.
    "own_end" -> listOf(Pulse(50, 0.7f, 0, p.fall))
    // You cannot talk: Heidrun's Banned.
    "busy" -> listOf(Pulse(90, 1f, 210, p.thud), Pulse(90, 1f, 0, p.thud))
    // Someone starts and stops talking: Heidrun's Voice and Devoice.
    "incoming_start" -> listOf(Pulse(50, 1f, 60, p.rise), Pulse(50, 1f, 0, p.rise))
    "incoming_end" -> listOf(Pulse(50, 0.5f, 0, p.fall))
    "connected" -> listOf(Pulse(90, 0.7f, 40, p.thud), Pulse(50, 0.7f, 50, p.rise), Pulse(50, 0.7f, 0, p.rise))
    "connection_lost" -> listOf(Pulse(90, 1f, 40, p.thud), Pulse(50, 1f, 50, p.fall), Pulse(50, 1f, 0, p.fall))
    "contact_online" -> listOf(Pulse(50, 0.7f, 70, p.rise), Pulse(40, 0.7f, 0, p.click))
    "contact_offline" -> listOf(Pulse(50, 0.7f, 70, p.fall), Pulse(40, 0.7f, 0, p.click))
    // Your turn ended for you: Heidrun's Kicked.
    "cut_off" -> listOf(Pulse(90, 1f, 40, p.thud), Pulse(50, 1f, 230, p.fall), Pulse(90, 1f, 0, p.thud))
    // Five seconds left: Heidrun's own notice.
    "time_warning" -> listOf(Pulse(20, 1f, 50, p.tick), Pulse(20, 1f, 50, p.tick), Pulse(20, 1f, 50, p.tick), Pulse(20, 1f, 0, p.tick))
    "invitation" -> listOf(Pulse(40, 1f, 40, p.click), Pulse(50, 1f, 40, p.rise), Pulse(50, 1f, 40, p.rise), Pulse(50, 1f, 0, p.rise))
    // Someone's keys changed: Heidrun's Unencrypted.
    "keys_changed" -> listOf(Pulse(40, 0.7f, 50, p.click), Pulse(50, 0.7f, 40, p.fall), Pulse(50, 0.7f, 0, p.fall))
    "message" -> listOf(Pulse(60, 1f, 60, p.spin), Pulse(50, 1f, 0, p.fall))
    "message_sent" -> listOf(Pulse(50, 0.5f, 0, p.fall))
    // A nudge: Heidrun's Knock.
    "nudge" -> listOf(Pulse(90, 0.7f, 70, p.thud), Pulse(90, 0.7f, 70, p.thud), Pulse(90, 0.7f, 0, p.thud))
    // A missed turn: Heidrun's Memo.
    "missed" -> listOf(Pulse(40, 0.7f, 80, p.click), Pulse(50, 0.7f, 180, p.rise), Pulse(50, 0.7f, 70, p.fall), Pulse(50, 0.7f, 0, p.rise))
    // An announcement: Heidrun's server alert.
    "announcement" -> listOf(Pulse(90, 1f, 40, p.thud), Pulse(90, 1f, 40, p.thud), Pulse(50, 1f, 40, p.rise), Pulse(50, 1f, 0, p.rise))
    else -> null
}
