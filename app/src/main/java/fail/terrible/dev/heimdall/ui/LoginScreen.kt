// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import fail.terrible.dev.heimdall.ui.kit.KeepOffScreenshots
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.engine.ConnectionState.Phase
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.FieldKind
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitField
import fail.terrible.dev.heimdall.ui.kit.SwitchRow
import fail.terrible.dev.heimdall.ui.kit.announcedWhenSettled

/**
 * Logging in: with address and password, or a login link from the account page; then a second
 * factor's code when the engine asks; [LinkScreen] shows the code that links this phone. Why a login failed is
 * read out once it settles. Logging in through the server's web page comes later.
 */
@Composable
fun LoginScreen(state: ConnectionState) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.phase) {
                Phase.CONNECTING -> Connecting(state)
                Phase.SECOND_FACTOR -> SecondFactor(state)
                else -> {
                    var signingUp by rememberSaveable { mutableStateOf(false) }
                    if (signingUp) SignupForm(state) { signingUp = false } else LoginForm(state) { signingUp = true }
                }
            }
        }
    }
}

@Composable
private fun Connecting(state: ConnectionState) {
    val text = stringResource(R.string.login_connecting, state.address)
    Heading(stringResource(R.string.login_heading), style = MaterialTheme.typography.headlineSmall)
    Text(text, Modifier.announcedWhenSettled(text))
    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

@Composable
private fun SecondFactor(state: ConnectionState) {
    var code by remember { mutableStateOf("") }
    Heading(stringResource(R.string.second_factor_heading), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(if (state.totp) R.string.second_factor_totp else R.string.second_factor_backup))
    val send = { if (code.isNotBlank()) Connection.secondFactor(code) }
    KitField(
        value = code,
        onValueChange = { code = it },
        label = stringResource(R.string.second_factor_code),
        kind = FieldKind.PLAIN,
        error = state.secondFactorProblem,
        announceError = true,
        imeAction = ImeAction.Done,
        onImeAction = send,
        modifier = Modifier.fillMaxWidth(),
    )
    KitButton(icon = Icons.Filled.Check, label = stringResource(R.string.second_factor_button), style = ButtonStyle.FILLED, onClick = send)
    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

/** Logged in, waiting for the account's keys: shown over the lists until they come. */
@Composable
fun LinkScreen(code: String) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { NeedsLink(code) }
    }
}

@Composable
private fun NeedsLink(code: String) {
    // The code that links this phone to the account: out of screenshots while shown.
    KeepOffScreenshots()
    Heading(stringResource(R.string.link_heading), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.link_explain))
    // Spaced out, so a screen reader reads it a character at a time.
    Text(code, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.announcedWhenSettled(code.toList().joinToString(" ")))
    // Or scanned, from Devices in the account's settings on a device that has the keys.
    QrCode(code, stringResource(R.string.link_code_qr))
    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

@Composable
private fun LoginForm(state: ConnectionState, onSignUp: () -> Unit) {
    val context = LocalContext.current
    val last = remember { Connection.lastLogin(context) }
    var address by rememberSaveable { mutableStateOf(state.address.ifEmpty { last.first }) }
    var server by rememberSaveable { mutableStateOf(last.second) }
    // Never saved across a restart of the screen: the password stays only as long as it is typed.
    var password by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var stay by rememberSaveable { mutableStateOf(true) }
    var problem by remember { mutableStateOf<String?>(null) }
    val needsAddress = stringResource(R.string.login_needs_address)
    val needsPassword = stringResource(R.string.login_needs_password)
    val needsLink = stringResource(R.string.login_needs_link)
    val logIn = {
        problem = when {
            address.isBlank() -> needsAddress
            password.isEmpty() -> needsPassword
            else -> null
        }
        if (problem == null) {
            Connection.logInWithPassword(context, address.trim(), server.trim(), password, stay)
            password = ""
        }
    }

    Heading(stringResource(R.string.login_heading), style = MaterialTheme.typography.headlineSmall)
    val said = problem ?: state.ended
    if (said != null) Text(said, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(said))
    KitField(
        value = address,
        onValueChange = { address = it },
        label = stringResource(R.string.login_address),
        hint = stringResource(R.string.login_address_hint),
        kind = FieldKind.EMAIL,
        imeAction = ImeAction.Next,
        modifier = Modifier.fillMaxWidth(),
    )
    KitField(
        value = password,
        onValueChange = { password = it },
        label = stringResource(R.string.login_password),
        kind = FieldKind.PASSWORD,
        imeAction = ImeAction.Done,
        onImeAction = logIn,
        modifier = Modifier.fillMaxWidth(),
    )
    KitField(
        value = server,
        onValueChange = { server = it },
        label = stringResource(R.string.login_server),
        hint = stringResource(R.string.login_server_hint),
        kind = FieldKind.HOST,
        modifier = Modifier.fillMaxWidth(),
    )
    SwitchRow(
        label = stringResource(R.string.login_stay),
        description = stringResource(R.string.login_stay_description),
        checked = stay,
        onCheckedChange = { stay = it },
    )
    KitButton(icon = Icons.AutoMirrored.Filled.Login, label = stringResource(R.string.login_button), style = ButtonStyle.FILLED, onClick = logIn)

    Heading(stringResource(R.string.login_link_heading))
    KitField(
        value = link,
        onValueChange = { link = it },
        label = stringResource(R.string.login_link),
        kind = FieldKind.PASSWORD,
        modifier = Modifier.fillMaxWidth(),
    )
    KitButton(
        icon = Icons.Filled.Link, label = stringResource(R.string.login_link_button),
        onClick = {
            if (link.isBlank()) {
                problem = needsLink
            } else {
                problem = null
                Connection.logInWithLink(context, link.trim(), stay)
                link = ""
            }
        },
    )
    // A login link as a QR code, from another device's account page: logs in once scanned.
    val scan = rememberQrScanner { scanned -> problem = null; Connection.logInWithLink(context, scanned.trim(), stay) }
    KitButton(icon = Icons.Filled.QrCodeScanner, label = stringResource(R.string.login_scan), onClick = scan)

    Heading(stringResource(R.string.signup_heading))
    KitButton(icon = Icons.Filled.PersonAdd, label = stringResource(R.string.signup_open), onClick = onSignUp)
}

/** Making an account, then logging in to it, as the desktop's Create account dialog. */
@Composable
private fun SignupForm(state: ConnectionState, onBack: () -> Unit) {
    val context = LocalContext.current
    var address by rememberSaveable { mutableStateOf("") }
    var server by rememberSaveable { mutableStateOf("") }
    // Never saved across a restart of the screen.
    var password by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val needsAddress = stringResource(R.string.login_needs_address)
    val needsPassword = stringResource(R.string.login_needs_password)
    val scan = rememberQrScanner { invite = it }
    Heading(stringResource(R.string.signup_heading), style = MaterialTheme.typography.headlineSmall)
    val said = problem ?: state.ended
    if (said != null) Text(said, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(said))
    KitField(value = address, onValueChange = { address = it }, label = stringResource(R.string.signup_address), hint = stringResource(R.string.login_address_hint), kind = FieldKind.EMAIL, modifier = Modifier.fillMaxWidth())
    KitField(value = password, onValueChange = { password = it }, label = stringResource(R.string.login_password), kind = FieldKind.PASSWORD, modifier = Modifier.fillMaxWidth())
    KitField(value = invite, onValueChange = { invite = it }, label = stringResource(R.string.signup_invite), hint = stringResource(R.string.signup_invite_about), kind = FieldKind.PASSWORD, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.QrCodeScanner, label = stringResource(R.string.qr_scan), onClick = scan)
    KitField(value = note, onValueChange = { note = it }, label = stringResource(R.string.signup_note), hint = stringResource(R.string.signup_note_about), singleLine = false, modifier = Modifier.fillMaxWidth())
    KitField(value = server, onValueChange = { server = it }, label = stringResource(R.string.login_server), hint = stringResource(R.string.login_server_hint), kind = FieldKind.HOST, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.PersonAdd, label = stringResource(R.string.signup_button), style = ButtonStyle.FILLED, onClick = {
        problem = when {
            address.isBlank() -> needsAddress
            password.isEmpty() -> needsPassword
            else -> null
        }
        if (problem == null) {
            Connection.signUp(context, address.trim(), server.trim(), password, invite, note)
            password = ""
            invite = ""
        }
    })
    KitButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = stringResource(R.string.signup_back), style = ButtonStyle.TEXT, onClick = onBack)
}
