// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.EngineEvent
import fail.terrible.dev.hermod.engine.Retention
import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.engine.find
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.PagedScreen
import fail.terrible.dev.hermod.ui.kit.SectionRow
import fail.terrible.dev.hermod.ui.kit.SwitchRow

/** No limit of its own (hermod-proto's `Retention::ANY`): whatever the level above allows. */
internal val KEEP_ANY = Retention(4294967295L, 4294967295L, 4294967295L, 4294967295L)

/**
 * A conversation's own settings, on one page, in the desktop's groups: On the list, Notifications,
 * Voice and History. Where this phone can have its own, the account's comes first and this
 * phone's under it. Each change is sent at once, and the engine says what changed.
 */
@Composable
fun ConversationSettingsScreen(state: ConnectionState, target: Target, name: String, onBack: () -> Unit) {
    val c = state.find(target)
    PagedScreen(stringResource(R.string.conversation_settings_of, name), target, onBack) {
        if (c == null) {
            Text(stringResource(R.string.conversation_settings_gone, name))
            return@PagedScreen
        }
        var action by rememberSaveable { mutableStateOf<ConversationAction?>(null) }
        action?.let { ConversationActionDialog(it, state, target, name, onDismiss = { action = null }) }
        var volumeOpen by rememberSaveable { mutableStateOf(false) }
        if (volumeOpen) VolumeDialog(name, target, c.volume, c.localVolume) { volumeOpen = false }

        Heading(stringResource(R.string.cs_on_the_list))
        SwitchRow(
            label = stringResource(R.string.cs_pinned_account),
            checked = c.pinned,
            onCheckedChange = { Connection.setPinned(target, it) },
            description = stringResource(R.string.cs_pinned_account_about),
        )
        ChoiceSetting(
            stringResource(R.string.cs_pinned_here),
            listOf(
                Choice<Boolean?>(null, stringResource(if (c.pinned) R.string.cs_pin_same_pinned else R.string.cs_pin_same_unpinned)),
                Choice<Boolean?>(true, stringResource(R.string.cs_pin_here)),
                Choice<Boolean?>(false, stringResource(R.string.cs_unpin_here)),
            ),
            c.localPinned,
            { if (it != c.localPinned) Connection.setLocalPinned(target, it) },
        )
        if (c is Channel) {
            KitButton(icon = Icons.Filled.Edit, label = stringResource(R.string.conversation_nickname), onClick = { action = ConversationAction.NICKNAME })
        }

        Heading(stringResource(R.string.cs_notifications))
        SwitchRow(
            label = stringResource(R.string.mute),
            checked = c.muted,
            onCheckedChange = { Connection.setMuted(target, it) },
            description = stringResource(R.string.cs_mute_about),
        )
        val appReads by Phone.settings.collectAsState()
        ChoiceSetting(
            stringResource(R.string.cs_read_aloud),
            listOf(
                Choice<Boolean?>(null, stringResource(if (appReads.readMessages) R.string.read_aloud_default_on else R.string.read_aloud_default_off)),
                Choice<Boolean?>(true, stringResource(R.string.read_aloud_on)),
                Choice<Boolean?>(false, stringResource(R.string.read_aloud_off)),
            ),
            c.readAloud,
            { if (it != c.readAloud) Connection.setReadAloud(target, it) },
        )

        Heading(stringResource(R.string.cs_voice))
        SwitchRow(
            label = stringResource(R.string.conversation_voice_off),
            checked = c.voiceMuted,
            onCheckedChange = { Connection.setVoiceMuted(target, it) },
            description = stringResource(R.string.cs_voice_muted_about),
        )
        SectionRow(
            label = stringResource(R.string.volume_menu),
            onClick = { volumeOpen = true },
            summary = volumePairWords(c.volume, c.localVolume),
            icon = Icons.AutoMirrored.Filled.VolumeUp,
        )

        Heading(stringResource(R.string.cs_history))
        ConversationKeep(state, target, c)
        AskFirstButton(
            icon = Icons.Filled.DeleteSweep,
            label = stringResource(R.string.cs_clear_here),
            title = stringResource(R.string.clear_title, name),
            question = stringResource(R.string.clear_body),
            confirmLabel = stringResource(R.string.clear_button),
            onConfirm = { Connection.clearHistory(target) },
        )
    }
}

/**
 * Keep on the server for, for one conversation: a contact's own, which both sides set, or a
 * channel's, which its Admins and Owners set and everyone else sees. The choices are the engine's,
 * within what the server keeps, with the one now chosen shown even if it is none of them.
 */
@Composable
private fun ConversationKeep(state: ConnectionState, target: Target, c: fail.terrible.dev.hermod.engine.Conversation) {
    val now = state.retention[target] ?: KEEP_ANY
    val nowJson = Connection.retentionJson(now)
    val nowWords = uniffi.hermod_mobile.keepWords(nowJson, false)
    val mayChange = c !is Channel || c.level == Role.ADMIN || c.level == Role.OWNER
    val most = state.keep?.most
    if (!mayChange || most == null) {
        // Read only: what it is, and who sets it.
        Text(
            if (mayChange) stringResource(R.string.cs_keep_now, nowWords)
            else stringResource(R.string.cs_keep_by_admins, nowWords),
        )
    } else {
        val choices = remember(most) { uniffi.hermod_mobile.keepChoices(Connection.retentionJson(most)) }
        fun retention(json: String) = runCatching { EngineEvent.json.decodeFromString(Retention.serializer(), json) }.getOrNull()
        val listed = choices.map { Choice(it.keep, it.label) }
        val current = listed.firstOrNull { retention(it.value) == now }?.value
        ChoiceSetting(
            stringResource(R.string.keep_history),
            if (current != null) listed else listed + Choice(nowJson, nowWords),
            current ?: nowJson,
            { v -> retention(v)?.takeIf { it != now }?.let { Connection.setRetention(target, it) } },
        )
    }
    Text(stringResource(R.string.cs_keep_about))
}
