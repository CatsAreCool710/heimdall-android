// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.ui.kit.AskFirstButton
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.ChoiceSetting
import fail.terrible.dev.heimdall.ui.kit.DialogAction
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitDialog
import fail.terrible.dev.heimdall.ui.kit.KitNumberField
import fail.terrible.dev.heimdall.ui.kit.SwitchRow

/**
 * Listening: all channels, one at a time, or scan. Changes to the mode and Talk back are sent at
 * once; the scan list, priority channel, hold time and how a change is said go in one go on Save.
 */
@Composable
internal fun ListeningDialog(state: ConnectionState, onDismiss: () -> Unit) {
    val l = state.listening
    val mode = l?.mode?.let(ListenRules::modeOf) ?: ListenMode.ALL
    // The scan settings as the dialog keeps them, from the engine's once it says them.
    var scan by remember(l) {
        mutableStateOf(
            ScanSettings(
                channels = l?.scan.orEmpty(),
                priority = l?.priority,
                hold = l?.hold ?: ListenRules.DEFAULT_HOLD,
                announce = l?.announce?.let(ListenRules::announceOf) ?: SwitchAnnounce.SPEECH,
            ),
        )
    }
    // Channels by the names the lists use, said as their rows say them.
    val channels = state.channels.map { it.name to ChannelWords.spoken(it) }
    KitDialog(
        title = stringResource(R.string.listening_title),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.listening_save)) {
            Connection.listen(scan.toJson())
            onDismiss()
        },
    ) {
        if (l == null) Text(stringResource(R.string.loading))
        ChoiceSetting(
            stringResource(R.string.listening_mode),
            listOf(
                Choice(ListenMode.ALL, stringResource(R.string.listening_all), stringResource(R.string.listening_all_about)),
                Choice(ListenMode.ONE, stringResource(R.string.listening_one), stringResource(R.string.listening_one_about)),
                Choice(ListenMode.SCAN, stringResource(R.string.listening_scan), stringResource(R.string.listening_scan_about)),
            ),
            mode,
            { Connection.listen(ListenRules.mode(it)) },
        )
        if (mode == ListenMode.ALL) {
            SwitchRow(
                label = stringResource(R.string.listening_talk_back),
                checked = l?.talkBack ?: false,
                onCheckedChange = { Connection.listen(ListenRules.talkBack(it)) },
                description = stringResource(R.string.listening_talk_back_about),
            )
            KitButton(icon = Icons.Filled.Link, label = stringResource(R.string.listening_connect_all), onClick = { Connection.setAllConnected(true) })
            AskFirstButton(
                label = stringResource(R.string.listening_disconnect_all),
                question = stringResource(R.string.listening_disconnect_all_ask),
                icon = Icons.Filled.LinkOff,
                destructive = false,
                onConfirm = { Connection.setAllConnected(false) },
            )
        }
        if (mode == ListenMode.SCAN) {
            Heading(stringResource(R.string.listening_scan_list))
            if (channels.isEmpty()) Text(stringResource(R.string.lists_no_private))
            for ((name, spoken) in channels) {
                SwitchRow(label = spoken, checked = name in scan.channels, onCheckedChange = { scan = scan.toggle(name, it) }, compact = true)
            }
            ChoiceSetting(
                stringResource(R.string.listening_priority),
                listOf(Choice<String?>(null, stringResource(R.string.listening_no_priority))) + channels.map { (name, spoken) -> Choice<String?>(name, spoken) },
                scan.priority,
                { scan = scan.prioritize(it) },
            )
        }
        if (mode != ListenMode.ALL || l?.talkBack == true) {
            KitNumberField(
                scan.hold,
                0..ListenRules.MOST_HOLD,
                { scan = scan.copy(hold = it) },
                stringResource(R.string.listening_hold),
                hint = stringResource(R.string.listening_hold_about),
            )
            ChoiceSetting(
                stringResource(R.string.listening_announce),
                listOf(
                    Choice(SwitchAnnounce.SPEECH, stringResource(R.string.listening_announce_speech)),
                    Choice(SwitchAnnounce.SOUND, stringResource(R.string.listening_announce_sound)),
                    Choice(SwitchAnnounce.OFF, stringResource(R.string.listening_announce_off)),
                ),
                scan.announce,
                { scan = scan.copy(announce = it) },
            )
        }
    }
}
