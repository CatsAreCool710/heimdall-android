// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import fail.terrible.dev.heimdall.audio.VoiceOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class PhoneSettingsTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun theOldStoresAreReadInOnceAndRemoved() {
        ctx.getSharedPreferences("background", Context.MODE_PRIVATE).edit()
            .putBoolean("start_after_restart", false)
            .putBoolean("message_notifications", false)
            .putString("through_dnd", ThroughDnd.ALARM.name)
            .commit()
        ctx.getSharedPreferences("audio", Context.MODE_PRIVATE).edit().putString("voice_output", "EARPIECE").commit()
        Phone.forget()
        Phone.load(ctx)
        val s = Phone.settings.value
        assertFalse(s.startAfterRestart)
        assertFalse(s.messageNotifications)
        assertEquals(ThroughDnd.ALARM, s.throughDnd)
        assertEquals(VoiceOutput.EARPIECE, s.voiceOutput)
        assertTrue(ctx.getSharedPreferences("background", Context.MODE_PRIVATE).all.isEmpty())
        // Read again from the one store, they stay.
        Phone.forget()
        Phone.load(ctx)
        assertEquals(VoiceOutput.EARPIECE, Phone.settings.value.voiceOutput)
        assertFalse(Phone.settings.value.startAfterRestart)
    }
}
