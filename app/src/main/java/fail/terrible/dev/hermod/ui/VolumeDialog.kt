// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KitSlider
import fail.terrible.dev.hermod.ui.kit.RadioGroup
import kotlin.math.roundToInt

/** The most a conversation can be turned up, in percent (hermod-proto's `MAX_VOLUME`). */
private const val MAX_VOLUME = 200

/**
 * A conversation's volume, as a pair, as the desktop app has it: the account's, on every device,
 * then this phone's, which is the same as the account's or its own. [account] and [here] are the
 * account's volume (null for 100) and this phone's own (null to follow the account). Nothing is
 * sent until OK, and only what changed; the engine says which it was.
 */
@Composable
fun VolumeDialog(name: String, target: Target, account: Int?, here: Int?, onDismiss: () -> Unit) {
    val accountNow = account ?: 100
    var everywhere by remember { mutableIntStateOf(accountNow) }
    var own by remember { mutableStateOf(here != null) }
    var phone by remember { mutableIntStateOf(here ?: accountNow) }
    KitDialog(
        title = stringResource(R.string.volume_of, name),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.ok)) {
            onDismiss()
            if (everywhere != accountNow) Connection.setVolume(target, everywhere)
            val wanted = if (own) phone else null
            if (wanted != here) Connection.setLocalVolume(target, wanted)
        },
    ) {
        Column {
            VolumeSlider(stringResource(R.string.volume_account), everywhere) { everywhere = it }
            Heading(stringResource(R.string.volume_here))
            RadioGroup(
                listOf(
                    Choice(false, stringResource(R.string.volume_same_as_account, everywhere)),
                    Choice(true, stringResource(R.string.volume_own_here)),
                ),
                own,
                { own = it },
            )
            if (own) VolumeSlider(stringResource(R.string.volume_own_slider), phone) { phone = it }
        }
    }
}

/** A conversation's volume, 0 to 200% in steps of ten, read as its percent. */
@Composable
private fun VolumeSlider(label: String, volume: Int, set: (Int) -> Unit) {
    KitSlider(
        value = volume.toFloat(),
        onValueChange = { set(((it / 10f).roundToInt() * 10).coerceIn(0, MAX_VOLUME)) },
        range = 0f..MAX_VOLUME.toFloat(),
        name = label,
        spoken = if (volume == 100) stringResource(R.string.volume_as_it_comes, volume) else stringResource(R.string.volume_percent, volume),
        steps = MAX_VOLUME / 10 - 1,
    )
}

/**
 * The pair as one line, for Conversation settings: "Your account: 100%. On this phone: same as
 * your account." [account] null is 100; [here] null follows the account.
 */
@Composable
internal fun volumePairWords(account: Int?, here: Int?): String {
    val a = account ?: 100
    return if (here == null) stringResource(R.string.volume_pair_same, a) else stringResource(R.string.volume_pair_own, a, here)
}
