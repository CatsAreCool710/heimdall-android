// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings


/**
 * What voice on the loudspeaker plays as while Do Not Disturb silences media: nothing changes
 * ([FOLLOW], so it is silenced too), a call (never silenced; on a headset if one is connected),
 * an alarm (silenced only where alarms are), or accessibility (at the screen reader's volume,
 * never silenced). Android letting Heimdall through Do Not Disturb counts as wanting it heard.
 */
enum class ThroughDnd { FOLLOW, CALL, ALARM, ACCESSIBILITY }
