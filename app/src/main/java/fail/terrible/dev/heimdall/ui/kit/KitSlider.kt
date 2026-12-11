/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
* Copyright (C) 2026 Heimdall contributors
*
* Copied from Heidrun for Heimdall: RemoteSafeSlider, from SettingsParts.kt; see the commit history for other changes.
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

package fail.terrible.dev.heimdall.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R

/**
 * A slider named [name] whose value is read as [spoken]. On TV it's minus and plus buttons that move
 * by [step] instead: a Slider takes D-pad left and right for its value, so remote focus can't leave
 * it (as Heidrun found).
 */
@Composable
fun RemoteSafeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    name: String,
    spoken: String,
    steps: Int = 0,
    disabledReason: String? = null,
) {
    // Greyed out while [disabledReason] is given, which is read with its value and shown under it.
    val enabled = disabledReason == null
    val state = if (enabled) spoken else "$spoken, $disabledReason"
    if (!isTvDevice()) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = name; stateDescription = state },
        )
        if (!enabled) Text(disabledReason!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {})
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Both stay enabled, doing nothing at the end of the range: a disabled button can't keep
        // focus, so the remote would lose its place. Each says the value, which the screen
        // reader reads out as it changes on the button in focus.
        StepButton(symbol = "−", description = stringResource(R.string.a11y_decrease, name), state = state, onClick = { if (enabled) onValueChange((value - step).coerceIn(range.start, range.endInclusive)) })
        Text(if (enabled) spoken else state, modifier = Modifier.weight(1f).clearAndSetSemantics {}, textAlign = TextAlign.Center)
        StepButton(symbol = "+", description = stringResource(R.string.a11y_increase, name), state = state, onClick = { if (enabled) onValueChange((value + step).coerceIn(range.start, range.endInclusive)) })
    }
}
