// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.content.Intent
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.KeepAliveService
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.VoiceTest
import fail.terrible.dev.heimdall.audio.VoiceOutput
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.FieldKind
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitField
import fail.terrible.dev.heimdall.ui.kit.SwitchRow
import fail.terrible.dev.heimdall.ui.kit.announcedWhenSettled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Runs the engine's storage check: a sentence either way. */
fun storageCheck(): String = try {
    uniffi.heimdall_mobile.checkStorage()
} catch (e: Exception) {
    "The encrypted history failed: ${e.message}"
}

/**
 * The checks, until the login screen comes: whether the engine works on this phone. Each result
 * is read out once it settles, without moving focus.
 */
@Composable
fun ChecksScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var armed by remember { mutableStateOf(VoiceTest.armed(context)) }
    var earpiece by remember { mutableStateOf(VoiceOutput.saved(context) == VoiceOutput.EARPIECE) }
    val needsAddress = stringResource(R.string.check_tls_needs_address)
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KitButton(label = stringResource(R.string.back), style = ButtonStyle.TEXT, onClick = onBack)
            Heading(stringResource(R.string.checks_heading), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.checks_intro))
            KitButton(
                label = stringResource(R.string.check_storage),
                style = ButtonStyle.FILLED,
                onClick = { scope.launch { result = withContext(Dispatchers.IO) { storageCheck() } } },
            )
            KitField(
                value = url,
                onValueChange = { url = it },
                label = stringResource(R.string.check_tls_address),
                kind = FieldKind.HOST,
                modifier = Modifier.fillMaxWidth(),
            )
            KitButton(
                label = stringResource(R.string.check_tls),
                onClick = {
                    if (!url.startsWith("https://") || url.length <= "https://".length) {
                        result = needsAddress
                    } else {
                        scope.launch { result = withContext(Dispatchers.IO) { uniffi.heimdall_mobile.checkTls(url) } }
                    }
                },
            )
            KitButton(
                label = stringResource(R.string.voice_test_now),
                onClick = {
                    context.startForegroundService(
                        Intent(context, KeepAliveService::class.java)
                            .setAction(KeepAliveService.ACTION_VOICE_TEST)
                            .putExtra(KeepAliveService.EXTRA_REASON, "the app, on screen"),
                    )
                },
            )
            SwitchRow(
                label = stringResource(R.string.voice_on_earpiece),
                description = stringResource(R.string.voice_on_earpiece_description),
                checked = earpiece,
                onCheckedChange = {
                    earpiece = it
                    VoiceOutput.save(context, if (it) VoiceOutput.EARPIECE else VoiceOutput.SPEAKER)
                },
            )
            SwitchRow(
                label = stringResource(R.string.voice_test_after_restart),
                description = stringResource(R.string.voice_test_after_restart_description),
                checked = armed,
                onCheckedChange = { armed = it; VoiceTest.arm(context, it) },
            )
            Heading(stringResource(R.string.result_heading))
            Text(result, modifier = Modifier.fillMaxWidth().announcedWhenSettled(result))
        }
    }
}
