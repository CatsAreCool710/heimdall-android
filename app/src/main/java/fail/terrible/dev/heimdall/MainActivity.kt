// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fail.terrible.dev.heimdall.settings.Phone
import fail.terrible.dev.heimdall.audio.VoiceOutput
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.ui.AdminScreen
import fail.terrible.dev.heimdall.ui.ConversationsScreen
import fail.terrible.dev.heimdall.ui.FeedbackHost
import fail.terrible.dev.heimdall.ui.LinkScreen
import fail.terrible.dev.heimdall.ui.LoginScreen
import fail.terrible.dev.heimdall.ui.MainMenu
import fail.terrible.dev.heimdall.ui.SettingsScreen
import fail.terrible.dev.heimdall.settings.ThemeMode
import fail.terrible.dev.heimdall.ui.theme.HeimdallTheme

/**
 * The one activity: the log-in screen until logged in, then the lists; the checks from either.
 * A saved login is used at once. A `heimdall://login?...` link from the account page logs in
 * with it (its token is never logged).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Phone.load(this)
        setContent { HeimdallTheme(themeMode = ThemeMode.SYSTEM) { FeedbackHost { AppRoot() } } }
        if (!openLoginLink(intent)) Connection.resume(this)
        runChecksFrom(intent)
    }

    override fun onResume() {
        super.onResume()
        // Opened: whatever Android held back after a restart is allowed now.
        Notifications.cancelOpenOnce(this)
        Notifications.shown = true
        Notifications.cancelMessages(this)
    }

    override fun onPause() {
        super.onPause()
        Notifications.shown = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLoginLink(intent)
        runChecksFrom(intent)
    }

    private fun openLoginLink(intent: Intent): Boolean {
        val link = intent.data?.takeIf { it.scheme == "heimdall" && it.host == "login" } ?: return false
        Connection.logInWithLink(this, link.toString(), stayLoggedIn = true)
        // Not kept in the activity's intent, where a restart would use it again.
        intent.data = null
        return true
    }

    // The checks can be run from adb as well as from the screen:
    //   am start -n <package>/fail.terrible.dev.heimdall.MainActivity --ez run_checks true
    //     [--es tls_url https://example.org/] [--ez arm_voice_test true|false]
    //     [--es voice_output SPEAKER|EARPIECE]
    private fun runChecksFrom(intent: Intent) {
        if (!intent.getBooleanExtra("run_checks", false)) return
        intent.getStringExtra("voice_output")?.let { name ->
            VoiceOutput.entries.firstOrNull { it.name == name }?.let { VoiceOutput.save(this, it) }
            Log.i(CHECK_TAG, "voice output: ${VoiceOutput.saved(this)}")
        }
        if (intent.hasExtra("arm_voice_test")) {
            VoiceTest.arm(this, intent.getBooleanExtra("arm_voice_test", false))
            Log.i(CHECK_TAG, "voice test after a restart: ${VoiceTest.armed(this)}")
        }
        val url = intent.getStringExtra("tls_url")
        Thread {
            Log.i(CHECK_TAG, storageCheck())
            if (url != null) Log.i(CHECK_TAG, uniffi.heimdall_mobile.checkTls(url))
            Log.i(CHECK_TAG, "engine ${uniffi.heimdall_mobile.buildInfo()}")
        }.start()
    }

    @Composable
    private fun AppRoot() {
        val state by Connection.state.collectAsStateWithLifecycle()
        var settings by rememberSaveable { mutableStateOf(false) }
        var admin by rememberSaveable { mutableStateOf(false) }
        val loggedIn = state.phase != ConnectionState.Phase.LOGGED_OUT
        val menu = MainMenu(
            settings = { settings = true },
            admin = { admin = true },
            exit = { Connection.exit(this); finishAndRemoveTask() },
        )
        when {
            settings && loggedIn -> SettingsScreen(state, onBack = { settings = false })
            admin && loggedIn -> AdminScreen(state, onBack = { admin = false })
            state.linkCode != null -> LinkScreen(state.linkCode!!)
            state.phase == ConnectionState.Phase.CONNECTED || state.phase == ConnectionState.Phase.RECONNECTING ->
                ConversationsScreen(state, menu)
            else -> LoginScreen(state)
        }
    }

    private companion object {
        const val CHECK_TAG = "HeimdallCheck"

        /** Runs the engine's storage check: a sentence either way. */
        fun storageCheck(): String = try {
            uniffi.heimdall_mobile.checkStorage()
        } catch (e: Exception) {
            "The encrypted history failed: ${e.message}"
        }
    }
}
