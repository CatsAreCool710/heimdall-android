// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.Target
import fail.terrible.dev.heimdall.settings.EngineAudio
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.DialogAction
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitDialog
import fail.terrible.dev.heimdall.ui.kit.RadioGroup
import fail.terrible.dev.heimdall.ui.kit.RemoteSafeSlider
import kotlin.math.roundToInt

/** The most a conversation can be turned up, in percent (heimdall-proto's `MAX_VOLUME`). */
private const val MAX_VOLUME = 200

/**
 * A conversation's volume, as the desktop app has it: one slider, and while volumes are synced
 * with your other devices, whether it applies to all of them or this phone only. Not synced, it
 * is this phone's alone. [account] and [here] are the account's volume and this phone's own.
 */
@Composable
fun VolumeDialog(name: String, target: Target, account: Int?, here: Int?, onDismiss: () -> Unit) {
    val audio by EngineAudio.settings.collectAsState()
    val synced = audio.syncVolumes
    val shown = here ?: if (synced) account ?: 100 else 100
    var volume by remember { mutableIntStateOf(shown) }
    var thisPhone by remember { mutableStateOf(here != null || !synced) }
    val label = stringResource(R.string.volume_of, name)
    KitDialog(
        title = label,
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.ok)) {
            onDismiss()
            if (synced && !thisPhone) {
                if (volume != (account ?: 100)) Connection.setVolume(target, volume)
                if (here != null) Connection.setLocalVolume(target, null)
            } else if (here != volume && (synced || volume != shown)) {
                Connection.setLocalVolume(target, volume)
            }
        },
    ) {
        Column {
            RemoteSafeSlider(
                value = volume.toFloat(),
                onValueChange = { volume = ((it / 10f).roundToInt() * 10).coerceIn(0, MAX_VOLUME) },
                range = 0f..MAX_VOLUME.toFloat(),
                step = 10f,
                name = label,
                spoken = if (volume == 100) stringResource(R.string.volume_as_it_comes, volume) else stringResource(R.string.volume_percent, volume),
                steps = MAX_VOLUME / 10 - 1,
            )
            if (synced) {
                Heading(stringResource(R.string.volume_applies_to))
                RadioGroup(
                    listOf(
                        Choice(false, stringResource(R.string.volume_all_devices)),
                        Choice(true, stringResource(R.string.volume_this_phone)),
                    ),
                    thisPhone,
                    { thisPhone = it },
                )
            }
        }
    }
}
