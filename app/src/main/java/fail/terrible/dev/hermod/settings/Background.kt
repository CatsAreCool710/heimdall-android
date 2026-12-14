// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.settings


/**
 * What voice on the loudspeaker plays as while Do Not Disturb silences media: nothing changes
 * ([FOLLOW], so it is silenced too), a call (never silenced; on a headset if one is connected),
 * an alarm (silenced only where alarms are), or accessibility (at the screen reader's volume,
 * never silenced). Android letting Hermod through Do Not Disturb counts as wanting it heard.
 */
enum class ThroughDnd { FOLLOW, CALL, ALARM, ACCESSIBILITY }
