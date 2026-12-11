// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import fail.terrible.dev.heimdall.audio.VoiceOutput
import fail.terrible.dev.heimdall.ui.ChecksScreen
import fail.terrible.dev.heimdall.ui.storageCheck
import fail.terrible.dev.heimdall.ui.theme.HeimdallTheme
import fail.terrible.dev.heimdall.settings.ThemeMode

/**
 * For now the screen of checks, until the login screen comes. They can also be run from a
 * computer, with the results in the log under the tag HeimdallCheck:
 *   adb shell am start -n fail.terrible.dev.heimdall.debug/fail.terrible.dev.heimdall.MainActivity --ez run_checks true --es tls_url https://example.org/
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HeimdallTheme(themeMode = ThemeMode.SYSTEM) { ChecksScreen() } }
        runChecksFrom(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        runChecksFrom(intent)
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

    private companion object {
        const val CHECK_TAG = "HeimdallCheck"
    }
}
