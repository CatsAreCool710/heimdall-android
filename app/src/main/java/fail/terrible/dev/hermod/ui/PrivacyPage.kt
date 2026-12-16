// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.settings.VoiceAhead
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.FieldKind
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.SwitchRow

/** Who is blocked from typed text: `@example.net` or `example.net` alone is a server, else a person. */
internal fun blockedOf(typed: String): Pair<String?, String?> {
    val t = typed.trim()
    return when {
        t.startsWith("@") -> null to t.removePrefix("@")
        "@" !in t && "." in t -> null to t
        else -> t to null
    }
}

/**
 * Settings > Privacy: whose contact requests and channel invites reach the account, and whom it
 * blocks, people and whole servers, with Unblock. Blocking asks first; nobody is told.
 */
@Composable
internal fun PrivacyPage(state: ConnectionState) {
    // Read receipts goes first here, for your account, on every device, added with the read marks
    // work. The account's part of this page (it and what follows to Reports) is to move under
    // Account > Privacy.
    // Turning it on with channels other servers reach: the engine asks first, naming them.
    SwitchRow(
        label = stringResource(R.string.privacy_local),
        checked = state.localAccount,
        onCheckedChange = { Connection.setLocalAccount(it) },
        description = stringResource(R.string.privacy_local_about),
        enabled = !state.localLocked,
        disabledReason = stringResource(R.string.privacy_local_locked),
    )
    ChoiceSetting(
        stringResource(R.string.privacy_invites_from),
        listOf(
            Choice("anyone", stringResource(R.string.privacy_from_anyone), stringResource(R.string.privacy_from_anyone_about)),
            Choice("server", stringResource(R.string.privacy_from_server), stringResource(R.string.privacy_from_server_about)),
            Choice("contacts", stringResource(R.string.privacy_from_contacts), stringResource(R.string.privacy_from_contacts_about)),
        ),
        state.invitesFrom,
        { Connection.setInvitesFrom(it) },
    )
    // The account's, on every device; never announced.
    SwitchRow(
        label = stringResource(R.string.privacy_receipts),
        checked = state.readReceipts,
        onCheckedChange = { Connection.setReceipts(it) },
        description = stringResource(R.string.privacy_receipts_about),
    )
    // This phone's, not the account's.
    val ctx = LocalContext.current
    val phone by Phone.settings.collectAsState()
    ChoiceSetting(
        stringResource(R.string.privacy_voice_ahead),
        listOf(
            Choice(VoiceAhead.ON_WIFI, stringResource(R.string.privacy_voice_ahead_wifi), stringResource(R.string.privacy_voice_ahead_wifi_about)),
            Choice(VoiceAhead.ALWAYS, stringResource(R.string.privacy_voice_ahead_always), stringResource(R.string.privacy_voice_ahead_always_about, Phone.MOBILE_CAP_MB)),
            Choice(VoiceAhead.OFF, stringResource(R.string.privacy_voice_ahead_off), stringResource(R.string.privacy_voice_ahead_off_about)),
        ),
        phone.voiceAhead,
        { v -> Phone.update(ctx) { it.copy(voiceAhead = v) }; Connection.setVoiceAhead(v) },
    )
    var reports by rememberSaveable { mutableIntStateOf(0) }
    Heading(stringResource(R.string.privacy_reports))
    KitButton(icon = Icons.Filled.Flag, label = stringResource(R.string.menu_sent_reports), onClick = { reports = 1 })
    KitButton(icon = Icons.Filled.Drafts, label = stringResource(R.string.menu_report_drafts), onClick = { reports = 2 })
    when (reports) {
        1 -> SentReportsDialog(state) { reports = 0 }
        2 -> ReportDraftsDialog(state) { reports = 0 }
    }
    Heading(stringResource(R.string.privacy_blocked))
    Text(stringResource(R.string.privacy_blocked_about))
    var typed by rememberSaveable { mutableStateOf("") }
    KitField(
        value = typed,
        onValueChange = { typed = it },
        label = stringResource(R.string.privacy_block_who),
        hint = stringResource(R.string.privacy_block_who_about),
        kind = FieldKind.EMAIL,
        modifier = Modifier.fillMaxWidth(),
    )
    val (person, domain) = blockedOf(typed)
    val shown = person ?: stringResource(R.string.privacy_everyone_on, domain.orEmpty())
    AskFirstButton(
        icon = Icons.Filled.Block, label = stringResource(R.string.privacy_block),
        enabled = typed.isNotBlank(),
        question = stringResource(R.string.privacy_block_ask, shown),
        onConfirm = { Connection.block(person, domain); typed = "" },
    )
    if (state.blockedPeople.isEmpty() && state.blockedDomains.isEmpty()) Text(stringResource(R.string.privacy_blocked_none))
    for (p in state.blockedPeople) {
        Text(p)
        KitButton(icon = Icons.Filled.CheckCircle, label = stringResource(R.string.privacy_unblock),
            description = stringResource(R.string.privacy_unblock_named, p), onClick = { Connection.block(p, null, on = false) })
    }
    for (d in state.blockedDomains) {
        val everyone = stringResource(R.string.privacy_everyone_on, d)
        Text(everyone)
        KitButton(icon = Icons.Filled.CheckCircle, label = stringResource(R.string.privacy_unblock),
            description = stringResource(R.string.privacy_unblock_named, everyone), onClick = { Connection.block(null, d, on = false) })
    }
}
