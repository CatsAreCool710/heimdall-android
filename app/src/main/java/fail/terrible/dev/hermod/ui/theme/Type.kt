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

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fail.terrible.dev.hermod.R

private fun TextStyle.withFamily(f: FontFamily): TextStyle = copy(fontFamily = f)

/** Open Sans, bundled in res/font in regular, italic, bold and bold italic. */
private val AppDefault = FontFamily(
    Font(R.font.opensans_regular, weight = FontWeight.Normal, style = FontStyle.Normal),
    Font(R.font.opensans_italic, weight = FontWeight.Normal, style = FontStyle.Italic),
    Font(R.font.opensans_bold, weight = FontWeight.Bold, style = FontStyle.Normal),
    Font(R.font.opensans_bold_italic, weight = FontWeight.Bold, style = FontStyle.Italic),
)

/**
 * Atkinson Hyperlegible, from the Braille Institute: letters drawn to be told apart at a
 * glance (I, l and 1; O and 0; b, d, p and q), for low vision.
 */
private val AppHyperlegible = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, weight = FontWeight.Normal, style = FontStyle.Normal),
    Font(R.font.atkinson_hyperlegible_italic, weight = FontWeight.Normal, style = FontStyle.Italic),
    Font(R.font.atkinson_hyperlegible_bold, weight = FontWeight.Bold, style = FontStyle.Normal),
    Font(R.font.atkinson_hyperlegible_bold_italic, weight = FontWeight.Bold, style = FontStyle.Italic),
)

private fun typographyFor(fam: FontFamily): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.withFamily(fam),
        displayMedium = base.displayMedium.withFamily(fam),
        displaySmall = base.displaySmall.withFamily(fam),
        headlineLarge = base.headlineLarge.withFamily(fam),
        headlineMedium = base.headlineMedium.withFamily(fam),
        headlineSmall = base.headlineSmall.withFamily(fam),
        titleLarge = base.titleLarge.withFamily(fam),
        titleMedium = base.titleMedium.withFamily(fam),
        titleSmall = base.titleSmall.withFamily(fam),
        bodyLarge = base.bodyLarge.withFamily(fam).copy(fontSize = 16.sp),
        bodyMedium = base.bodyMedium.withFamily(fam),
        bodySmall = base.bodySmall.withFamily(fam),
        labelLarge = base.labelLarge.withFamily(fam),
        labelMedium = base.labelMedium.withFamily(fam),
        labelSmall = base.labelSmall.withFamily(fam),
    )
}

private val DefaultTypography = typographyFor(AppDefault)
private val ReadableTypography = typographyFor(AppHyperlegible)

/** The type for every screen: Open Sans, or Atkinson Hyperlegible when [readable]. */
fun typography(readable: Boolean): Typography = if (readable) ReadableTypography else DefaultTypography
