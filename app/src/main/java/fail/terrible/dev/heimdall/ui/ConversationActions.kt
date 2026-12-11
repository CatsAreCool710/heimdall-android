// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import fail.terrible.dev.heimdall.ui.kit.AskFirstButton
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.RemoveModerator
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.automirrored.filled.Logout
import fail.terrible.dev.heimdall.ui.kit.IconMenuItem
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.engine.Target
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import fail.terrible.dev.heimdall.ui.kit.FieldKind
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.InfoDialog
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitField
import fail.terrible.dev.heimdall.ui.kit.KitNumberField
import fail.terrible.dev.heimdall.ui.kit.RadioGroup
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The dialogs a conversation's menu opens, as the desktop's Conversations and Admin menus. */
enum class ConversationAction { WHO, READ_ALOUD, VERIFY, LINK, INVITE, CHANNEL_ADMIN, CLEAR, REMOVE }

/** A conversation's own: what is shown about it in the lists. */
private class About(val admin: Boolean, val readAloud: Boolean?, val voiceMuted: Boolean)

private fun about(state: ConnectionState, target: Target): About? = when (target.kind) {
    Target.Kind.CHANNEL -> state.channels.firstOrNull { it.name == target.name }?.let {
        About(it.admin, it.readAloud, it.voiceMuted)
    }
    Target.Kind.CONTACT -> state.contacts.firstOrNull { it.name == target.name }?.let {
        About(false, it.readAloud, it.voiceMuted)
    }
}

/**
 * The items of a conversation's menu beyond playing, muting, volume and pins: each acts at once,
 * or opens [open]'s dialog.
 */
@Composable
fun ConversationMenuItems(state: ConnectionState, target: Target, close: () -> Unit, open: (ConversationAction) -> Unit) {
    val a = about(state, target) ?: return
    MenuItem(stringResource(R.string.conversation_nudge), Icons.Filled.Vibration, close) { Connection.nudge(target) }
    MenuItem(stringResource(R.string.conversation_who), Icons.Filled.Groups, close) { open(ConversationAction.WHO) }
    MenuItem(stringResource(R.string.conversation_solo), Icons.Filled.Headphones, close) { Connection.solo(target) }
    MenuItem(stringResource(R.string.conversation_unsolo), Icons.Filled.HeadsetOff, close) { Connection.solo(null) }
    MenuItem(stringResource(if (a.voiceMuted) R.string.conversation_voice_on else R.string.conversation_voice_off), if (a.voiceMuted) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, close) {
        Connection.setVoiceMuted(target, !a.voiceMuted)
    }
    MenuItem(stringResource(R.string.conversation_read_aloud), Icons.Filled.RecordVoiceOver, close) { open(ConversationAction.READ_ALOUD) }
    when (target.kind) {
        Target.Kind.CONTACT -> MenuItem(stringResource(R.string.conversation_verify), Icons.Filled.VerifiedUser, close) { open(ConversationAction.VERIFY) }
        Target.Kind.CHANNEL -> {
            MenuItem(stringResource(R.string.conversation_link), Icons.Filled.Share, close) { open(ConversationAction.LINK) }
            MenuItem(stringResource(R.string.conversation_invite), Icons.Filled.PersonAdd, close) { open(ConversationAction.INVITE) }
            if (a.admin) MenuItem(stringResource(R.string.conversation_channel_admin), Icons.Filled.AdminPanelSettings, close) { open(ConversationAction.CHANNEL_ADMIN) }
        }
    }
    MenuItem(stringResource(R.string.conversation_clear), Icons.Filled.DeleteSweep, close) { open(ConversationAction.CLEAR) }
    MenuItem(stringResource(R.string.conversation_remove), Icons.Filled.Delete, close) { open(ConversationAction.REMOVE) }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, close: () -> Unit, act: () -> Unit) {
    IconMenuItem(label, icon) { close(); act() }
}

@Composable
fun ConversationActionDialog(action: ConversationAction, state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    when (action) {
        ConversationAction.WHO -> WhoDialog(state, target, name, onDismiss)
        ConversationAction.READ_ALOUD -> ReadAloudDialog(state, target, name, onDismiss)
        ConversationAction.VERIFY -> VerifyDialog(state, target, name, onDismiss)
        ConversationAction.LINK -> ChannelLinkDialog(state, target.name, onDismiss)
        ConversationAction.INVITE -> OneFieldDialog(
            title = stringResource(R.string.invite_title, name),
            label = stringResource(R.string.add_contact_address),
            hint = stringResource(R.string.invite_about),
            confirm = stringResource(R.string.invite_button),
            kind = FieldKind.EMAIL,
            onDismiss = onDismiss,
        ) { Connection.inviteToChannel(target.name, it) }
        ConversationAction.CHANNEL_ADMIN -> ChannelAdminDialog(target.name, onDismiss)
        ConversationAction.CLEAR -> ConfirmDialog(
            title = stringResource(R.string.clear_title, name),
            body = stringResource(R.string.clear_body),
            confirmLabel = stringResource(R.string.clear_button),
            onConfirm = { Connection.clearHistory(target); onDismiss() },
            onDismiss = onDismiss,
        )
        ConversationAction.REMOVE -> ConfirmDialog(
            title = stringResource(R.string.remove_title, name),
            body = stringResource(if (target.kind == Target.Kind.CHANNEL) R.string.remove_channel_body else R.string.remove_contact_body),
            confirmLabel = stringResource(R.string.remove_button),
            onConfirm = { Connection.remove(target); onDismiss() },
            onDismiss = onDismiss,
        )
    }
}

/** Who can hear the conversation, asked for as it opens. */
@Composable
private fun WhoDialog(state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    LaunchedEffect(target) { Connection.whoCanHear(target) }
    InfoDialog(title = stringResource(R.string.who_title, name), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val a = state.audience?.takeIf { it.conversation == target }
            if (a == null) {
                Text(stringResource(R.string.loading))
            } else {
                Text(stringResource(R.string.who_online, a.online))
                for (h in a.hearers) {
                    val parts = buildList {
                        add(h.displayName?.let { "$it, ${h.address}" } ?: h.address)
                        add(stringResource(if (h.online) R.string.who_is_online else R.string.who_is_offline))
                        if (h.verified) add(stringResource(R.string.who_verified))
                        if (h.bot) add(stringResource(R.string.who_bot))
                    }
                    Text(parts.joinToString(", "))
                }
                if (a.strangers.isNotEmpty()) Text(stringResource(R.string.who_strangers, a.strangers.joinToString(", ")))
            }
        }
    }
}

/** Whether its messages are read aloud: as the app's setting, always, or never. */
@Composable
private fun ReadAloudDialog(state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    val current = about(state, target)?.readAloud
    InfoDialog(title = stringResource(R.string.read_aloud_title, name), onDismiss = onDismiss) {
        Column {
            RadioGroup(
                listOf(
                    Choice<Boolean?>(null, stringResource(R.string.read_aloud_default)),
                    Choice<Boolean?>(true, stringResource(R.string.read_aloud_on)),
                    Choice<Boolean?>(false, stringResource(R.string.read_aloud_off)),
                ),
                current,
                { Connection.setReadAloud(target, it) },
            )
        }
    }
}

/** A contact's safety words, to compare by voice or in person, and marking them verified. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerifyDialog(state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    LaunchedEffect(target) { Connection.safetyWords(target.name) }
    val verified = state.contacts.firstOrNull { it.name == target.name }?.verified ?: false
    InfoDialog(title = stringResource(R.string.verify_title, name), onDismiss = { Connection.forgetSafetyWords(); onDismiss() }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.verify_about))
            val words = state.safetyWords?.takeIf { it.contact == target.name }
            if (words == null) Text(stringResource(R.string.loading))
            words?.rows?.forEach { row ->
                Heading(stringResource(if (row.own) R.string.verify_yours else R.string.verify_theirs, row.address))
                Text(row.words.joinToString(" "))
            }
            Text(stringResource(if (verified) R.string.verify_is_verified else R.string.verify_not_verified))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!verified) KitButton(icon = Icons.Filled.VerifiedUser, label = stringResource(R.string.verify_match), onClick = { Connection.setVerified(target.name, true) })
                else KitButton(icon = Icons.Filled.GppBad, label = stringResource(R.string.verify_unmark), onClick = { Connection.setVerified(target.name, false) })
                KitButton(icon = Icons.Filled.Key, label = stringResource(R.string.verify_accept_keys), onClick = { Connection.acceptKeys(target.name) })
            }
        }
    }
}

/** A channel's link, asked for as it opens, to share as text or a QR code. */
@Composable
private fun ChannelLinkDialog(state: ConnectionState, channel: String, onDismiss: () -> Unit) {
    LaunchedEffect(channel) { Connection.channelLink(channel) }
    val link = state.channelLink?.takeIf { it.channel == channel }
    val close = { Connection.forgetChannelLink(); onDismiss() }
    if (link == null) {
        InfoDialog(title = stringResource(R.string.link_title, channel), onDismiss = close) { Text(stringResource(R.string.loading)) }
    } else {
        LinkDialog(
            title = stringResource(R.string.link_title, channel),
            about = stringResource(if (link.private) R.string.link_private_about else R.string.link_public_about),
            link = link.link,
            secret = link.private,
            shareable = true,
            onDismiss = close,
        )
    }
}

/**
 * A channel admin's tools, as the desktop's Admin menu: putting someone out or back, its admins,
 * its longest turn and welcome message, and who may join.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelAdminDialog(channel: String, onDismiss: () -> Unit) {
    var who by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableIntStateOf(0) }
    var welcome by rememberSaveable { mutableStateOf("") }
    fun moderate(name: String, value: String) = Connection.moderate(channel, buildJsonObject { put(name, value) })
    InfoDialog(title = stringResource(R.string.channel_admin_title, channel), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(stringResource(R.string.channel_admin_people))
            KitField(value = who, onValueChange = { who = it }, label = stringResource(R.string.channel_admin_who), kind = FieldKind.EMAIL, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val enabled = who.isNotBlank()
                AskFirstButton(icon = Icons.AutoMirrored.Filled.Logout, label = stringResource(R.string.channel_admin_kick), enabled = enabled,
                    question = stringResource(R.string.ask_kick, who.trim(), channel), onConfirm = { moderate("Kick", who.trim()) })
                AskFirstButton(icon = Icons.Filled.Block, label = stringResource(R.string.channel_admin_ban), enabled = enabled,
                    question = stringResource(R.string.ask_ban, who.trim(), channel), onConfirm = { moderate("Ban", who.trim()) })
                KitButton(icon = Icons.Filled.CheckCircle, label = stringResource(R.string.channel_admin_unban), enabled = enabled, onClick = { moderate("Unban", who.trim()) })
                KitButton(icon = Icons.Filled.AdminPanelSettings, label = stringResource(R.string.channel_admin_make_admin), enabled = enabled, onClick = { moderate("MakeAdmin", who.trim()) })
                AskFirstButton(icon = Icons.Filled.RemoveModerator, label = stringResource(R.string.channel_admin_remove_admin), enabled = enabled,
                    question = stringResource(R.string.ask_remove_channel_admin, who.trim(), channel), onConfirm = { moderate("RemoveAdmin", who.trim()) })
            }
            Heading(stringResource(R.string.channel_admin_rules))
            KitNumberField(
                value = limit,
                range = 0..600,
                onCommit = { limit = it },
                label = stringResource(R.string.new_channel_talk_limit),
                hint = stringResource(R.string.new_channel_talk_limit_about),
            )
            KitButton(icon = Icons.Filled.Timer, label = stringResource(R.string.channel_admin_set_limit), onClick = {
                Connection.moderate(channel, buildJsonObject { put("TalkLimit", limit) })
            })
            KitField(
                value = welcome,
                onValueChange = { welcome = it },
                label = stringResource(R.string.new_channel_welcome),
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.channel_admin_set_welcome), onClick = { moderate("Welcome", welcome.trim()) })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KitButton(icon = Icons.Filled.Lock, label = stringResource(R.string.channel_admin_private), onClick = { Connection.moderate(channel, JsonPrimitive("MakePrivate")) })
                KitButton(icon = Icons.Filled.LockOpen, label = stringResource(R.string.channel_admin_public), onClick = { Connection.moderate(channel, JsonPrimitive("MakePublic")) })
                KitButton(icon = Icons.Filled.Gavel, label = stringResource(R.string.channel_admin_show), onClick = { Connection.moderate(channel, JsonPrimitive("Show")) })
            }
        }
    }
}
