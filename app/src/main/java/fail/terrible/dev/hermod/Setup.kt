// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

/*
 * The setup after the first login, as Heidrun's: each thing Hermod needs from Android, explained
 * before it is asked, one at a time. Each step only asks for what Settings, Connection, Setup
 * checklist shows and asks for again, so everything stays changeable there.
 */

/** The setup's steps, in the order they are shown, as kept in [fail.terrible.dev.hermod.settings.PhoneSettings.setupSeen]. */
enum class SetupItem { NOTIFICATIONS, MICROPHONE, NEARBY_DEVICES, BATTERY, PUSH }

/** What Hermod has now: each permission, running unrestricted, and push wake-up on. */
data class SetupFacts(
    val notifications: Boolean,
    val microphone: Boolean,
    val nearbyDevices: Boolean,
    val battery: Boolean,
    val push: Boolean,
) {
    /** Whether [item] is already allowed, or on. */
    fun has(item: SetupItem): Boolean = when (item) {
        SetupItem.NOTIFICATIONS -> notifications
        SetupItem.MICROPHONE -> microphone
        SetupItem.NEARBY_DEVICES -> nearbyDevices
        SetupItem.BATTERY -> battery
        SetupItem.PUSH -> push
    }
}

/**
 * The steps the setup shows: those not allowed yet that the person has not already gone past,
 * with Next or Not now. A step skipped is never asked again at launch.
 */
fun setupSteps(facts: SetupFacts, seen: Set<String>): List<SetupItem> =
    SetupItem.entries.filter { !facts.has(it) && it.name !in seen }

/** Whether the setup still has steps the person has not gone past, granted or not. */
fun setupUnfinished(seen: Set<String>): Boolean = SetupItem.entries.any { it.name !in seen }
