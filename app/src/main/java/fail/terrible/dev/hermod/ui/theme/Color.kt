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

import androidx.compose.ui.graphics.Color

// Single blue accent
val HexBlueLight = Color(0xFF2563EB)   // Tailwind blue-600
val HexBlueDark  = Color(0xFF93C5FD)   // blue-300legible on dark without neon
 
// Neutral slate: used for secondary roles (chips, selected state, etc.)
val HexSlateLight = Color(0xFF475569)  // slate-600
val HexSlateDark  = Color(0xFF94A3B8)  // slate-400
 
// Muted steel: used for tertiary / "scroll to unread" / find highlights.
val HexSteelLight = Color(0xFF64748B)  // slate-500
val HexSteelDark  = Color(0xFF8B98A8)  // desaturated blue-grey
 
// App surfaces: very slightly blue-tinted neutrals, not pure grey
val LightBackground    = Color(0xFFF8FAFC)  // near-white
val LightSurface       = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEFF2F7) // subtle card background
val LightOutline       = Color(0xFF64748B)  // slate-500: 4.2:1 or more on the light surfaces

val DarkBackground     = Color(0xFF0D1117)  // GitHub-dark styledark navy
val DarkSurface        = Color(0xFF161B22)  // slightly lighter panel
val DarkSurfaceVariant = Color(0xFF1C2330)  // card / sidebar
val DarkOutline        = Color(0xFF8B98A8)  // blue-grey: 5.3:1 or more on the dark surfaces
val DarkOutlineVariant = Color(0xFF2D3748)  // subtle dividers
