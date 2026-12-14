// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall

import androidx.compose.ui.res.stringResource
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.settings.Phone
import fail.terrible.dev.heimdall.ui.kit.LocalThickFocus
import kotlinx.coroutines.delay
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fail.terrible.dev.heimdall.audio.VoiceOutput
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.ui.AboutScreen
import fail.terrible.dev.heimdall.ui.JoinRules
import fail.terrible.dev.heimdall.ui.AdminPage
import fail.terrible.dev.heimdall.ui.AdminScreen
import fail.terrible.dev.heimdall.ui.ConversationsScreen
import fail.terrible.dev.heimdall.ui.FeedbackHost
import fail.terrible.dev.heimdall.ui.LinkScreen
import fail.terrible.dev.heimdall.ui.LoginScreen
import fail.terrible.dev.heimdall.ui.MainMenu
import fail.terrible.dev.heimdall.ui.SettingsScreen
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
        setContent { AccessibleTheme { FeedbackHost { AppRoot() } } }
        Connection.resume(this)
        // A link is new only on a fresh start: not when Android recreates the activity, or Recents
        // opens it again with the intent it first had.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) offerLoginLink(intent) else intent.data = null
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
        offerLoginLink(intent)
        runChecksFrom(intent)
    }

    /** A login link from another app or a web page: offered, and used only once the person says yes. */
    private fun offerLoginLink(intent: Intent) {
        val data = intent.data?.takeIf { it.scheme == "heimdall" } ?: return
        when (data.host) {
            "login" -> Connection.offerLoginLink(data.toString())
            // A channel or contact link: the engine asks first, once logged in.
            in JoinRules.JOIN_HOSTS -> Connection.askJoinLinkWhenIn(data.toString())
            else -> return
        }
        // Not kept in the activity's intent, where a restart would use it again.
        intent.data = null
    }

    // The checks can be run from adb as well as from the screen:
    //   am start -n <package>/fail.terrible.dev.heimdall.MainActivity --ez run_checks true
    //     [--es tls_url https://example.org/] [--ez arm_voice_test true|false]
    //     [--es voice_output SPEAKER|EARPIECE]
    private fun runChecksFrom(intent: Intent) {
        // Debug builds only: the activity is exported, and any app could otherwise change the
        // voice output, make a request to any address, or arm the voice test for every boot.
        if (!BuildConfig.DEBUG || !intent.getBooleanExtra("run_checks", false)) return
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
        var adminStart by rememberSaveable { mutableStateOf<AdminPage?>(null) }
        var about by rememberSaveable { mutableStateOf(false) }
        val loggedIn = state.phase != ConnectionState.Phase.LOGGED_OUT
        val menu = MainMenu(
            settings = { settings = true },
            admin = { adminStart = it; admin = true },
            about = { about = true },
            exit = { Connection.exit(this); finishAndRemoveTask() },
        )
        // The engine asks before joining from a link, creating a channel of a name taken, and the like.
        val question by Connection.question.collectAsStateWithLifecycle()
        question?.let { q ->
            ConfirmDialog(
                title = stringResource(R.string.question_title),
                body = q.text,
                confirmLabel = stringResource(R.string.yes),
                onConfirm = { Connection.answer(true) },
                onDismiss = { Connection.answer(false) },
                destructive = false,
            )
        }
        val offered by Connection.offeredLogin.collectAsStateWithLifecycle()
        offered?.let { o ->
            ConfirmDialog(
                title = stringResource(R.string.login_offer_title),
                body = if (loggedIn && state.address.isNotEmpty()) {
                    stringResource(R.string.login_offer_replaces, o.address, o.server, state.address)
                } else {
                    stringResource(R.string.login_offer_body, o.address, o.server)
                },
                confirmLabel = stringResource(R.string.login_offer_yes),
                onConfirm = { Connection.acceptOfferedLogin(this) },
                onDismiss = { Connection.declineOfferedLogin() },
                destructive = false,
            )
        }
        when {
            about -> AboutScreen(onBack = { about = false })
            settings && loggedIn -> SettingsScreen(state, onBack = { settings = false })
            admin && loggedIn -> AdminScreen(state, adminStart, onBack = { admin = false })
            state.linkCode != null -> LinkScreen(state.linkCode!!)
            state.phase == ConnectionState.Phase.CONNECTED || state.phase == ConnectionState.Phase.RECONNECTING ->
                ConversationsScreen(state, menu)
            else -> LoginScreen(state, onAbout = { about = true })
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

/**
 * The theme and the accessibility settings that reach every screen: contrast, font, undimmed
 * text, focus outline, touch size, the screen kept on, and the frame that flashes for a message.
 */
@Composable
private fun AccessibleTheme(content: @Composable () -> Unit) {
    val p by Phone.settings.collectAsState()
    HeimdallTheme(
        themeMode = p.theme,
        readableFont = p.readableFont,
        fullStrengthText = p.fullStrengthText,
    ) {
        CompositionLocalProvider(
            LocalThickFocus provides p.thickFocus,
            LocalMinimumInteractiveComponentSize provides if (p.largerTargets) 56.dp else 48.dp,
        ) {
            val view = LocalView.current
            DisposableEffect(p.keepScreenOn) {
                view.keepScreenOn = p.keepScreenOn
                onDispose { view.keepScreenOn = false }
            }
            var flashing by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                Connection.alerts.collect {
                    flashing = true
                    delay(FLASH_MS)
                    flashing = false
                }
            }
            Box(Modifier.fillMaxSize()) {
                content()
                if (flashing) {
                    // Seen, not read: the message itself is read or shown as usual.
                    Box(
                        Modifier.fillMaxSize()
                            .border(12.dp, MaterialTheme.colorScheme.primary)
                            .clearAndSetSemantics { },
                    )
                }
            }
        }
    }
}

private const val FLASH_MS = 600L
