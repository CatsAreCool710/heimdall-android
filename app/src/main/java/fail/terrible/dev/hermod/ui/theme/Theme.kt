/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
* Copyright 2026 Jeremiah Ticket and the Hermod contributors
*
* Copied from Heidrun for Hermod: package renamed; see the commit history for other changes.
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package fail.terrible.dev.hermod.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import fail.terrible.dev.hermod.settings.ThemeMode

private val DarkColorScheme = darkColorScheme(
    // Single blue accent
    primary = HexBlueDark,
    onPrimary = Color(0xFF0D1117),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFBFDBFE),

    // Neutral slate:  secondary roles only, no competing hue
    secondary = HexSlateDark,
    onSecondary = Color(0xFF0D1117),
    secondaryContainer = Color(0xFF1E2533),
    onSecondaryContainer = Color(0xFFCDD5E0),

    // Muted steel: informational surfaces (unread pill, find highlight)
    tertiary = HexSteelDark,
    onTertiary = Color(0xFF0D1117),
    tertiaryContainer = Color(0xFF1A2030),
    onTertiaryContainer = Color(0xFFB8C5D6),

    background = DarkBackground,
    onBackground = Color(0xFFE6EDF3),
    surface = DarkSurface,
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFACB8C8),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = HexBlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A5F),

    secondary = HexSlateLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF1E293B),

    tertiary = HexSteelLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE8EEF4),
    onTertiaryContainer = Color(0xFF334155),

    background = LightBackground,
    onBackground = Color(0xFF0F172A),
    surface = LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
)

/**
 * High contrast, for low vision: pure black or white behind full-strength text (no grey
 * secondary text), one strong accent, and outlines that show every control's edge. Each
 * pairing is at least 7:1, WCAG's enhanced level.
 */
private val HighContrastDarkScheme = darkColorScheme(
    primary             = Color(0xFFFFFF00),
    onPrimary           = Color.Black,
    primaryContainer    = Color(0xFFFFFF00),
    onPrimaryContainer  = Color.Black,
    secondary           = Color(0xFF00FFFF),
    onSecondary         = Color.Black,
    secondaryContainer  = Color(0xFF00FFFF),
    onSecondaryContainer = Color.Black,
    tertiary            = Color(0xFF00FFFF),
    onTertiary          = Color.Black,
    tertiaryContainer   = Color(0xFF00FFFF),
    onTertiaryContainer = Color.Black,
    background          = Color.Black,
    onBackground        = Color.White,
    surface             = Color.Black,
    onSurface           = Color.White,
    surfaceVariant      = Color.Black,
    onSurfaceVariant    = Color.White,
    surfaceContainerLowest  = Color.Black,
    surfaceContainerLow     = Color.Black,
    surfaceContainer        = Color.Black,
    surfaceContainerHigh    = Color(0xFF121212),
    surfaceContainerHighest = Color(0xFF1C1C1C),
    outline             = Color.White,
    outlineVariant      = Color.White,
    error               = Color(0xFFFF8080),
    onError             = Color.Black,
    errorContainer      = Color(0xFFFF8080),
    onErrorContainer    = Color.Black,
    scrim               = Color(0xE6000000),
)

private val HighContrastLightScheme = lightColorScheme(
    primary             = Color(0xFF0000A0),
    onPrimary           = Color.White,
    primaryContainer    = Color(0xFF0000A0),
    onPrimaryContainer  = Color.White,
    secondary           = Color(0xFF5B0080),
    onSecondary         = Color.White,
    secondaryContainer  = Color(0xFF5B0080),
    onSecondaryContainer = Color.White,
    tertiary            = Color(0xFF5B0080),
    onTertiary          = Color.White,
    tertiaryContainer   = Color(0xFF5B0080),
    onTertiaryContainer = Color.White,
    background          = Color.White,
    onBackground        = Color.Black,
    surface             = Color.White,
    onSurface           = Color.Black,
    surfaceVariant      = Color.White,
    onSurfaceVariant    = Color.Black,
    surfaceContainerLowest  = Color.White,
    surfaceContainerLow     = Color.White,
    surfaceContainer        = Color.White,
    surfaceContainerHigh    = Color(0xFFF0F0F0),
    surfaceContainerHighest = Color(0xFFE6E6E6),
    outline             = Color.Black,
    outlineVariant      = Color.Black,
    error               = Color(0xFFA00000),
    onError             = Color.White,
    errorContainer      = Color(0xFFA00000),
    onErrorContainer    = Color.White,
    scrim               = Color(0xE6000000),
)

@Composable
fun HermodTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Atkinson Hyperlegible instead of Open Sans. */
    readableFont: Boolean = false,
    /** Secondary text at full strength: the dimmed text roles use the main text color. */
    fullStrengthText: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.HIGH_CONTRAST_DARK -> HighContrastDarkScheme
        ThemeMode.HIGH_CONTRAST_LIGHT -> HighContrastLightScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkColorScheme else LightColorScheme
    }
    MaterialTheme(
        colorScheme = if (fullStrengthText) colorScheme.copy(
            onSurfaceVariant = colorScheme.onSurface,
            outline = colorScheme.onSurface,
        ) else colorScheme,
        typography = typography(readableFont),
        shapes = HexShapes,
        content = content
    )
}
