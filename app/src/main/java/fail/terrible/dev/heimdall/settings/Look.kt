// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings

/**
 * How Heimdall looks, as the person chooses it: the choices the theme copied from Heidrun takes.
 * Kept with the settings, which come with step 8 of the Android plan.
 */
enum class ThemeMode { SYSTEM, LIGHT, DARK, HIGH_CONTRAST_DARK, HIGH_CONTRAST_LIGHT }

/** The accent colour for the Light, Dark and System themes; [seed] is its ARGB colour. */
enum class ThemeColor(val seed: Long?) {
    DEFAULT(null),
    DYNAMIC(null),
    TEAL(0xFF14B8A6),
    GREEN(0xFF22C55E),
    PURPLE(0xFF8B5CF6),
    PINK(0xFFEC4899),
    ORANGE(0xFFF97316),
    RED(0xFFEF4444),
    CUSTOM(null),
}

/** The typeface: Atkinson Hyperlegible tells I, l and 1 apart, and O and 0. */
enum class FontChoice { OPEN_SANS, INTER, MONOSPACE, ATKINSON_HYPERLEGIBLE, CUSTOM }
