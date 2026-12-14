// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall

import android.app.Application
import fail.terrible.dev.heimdall.audio.PhoneAudio
import fail.terrible.dev.heimdall.data.SecretSafe
import fail.terrible.dev.heimdall.engine.HeimdallNative

class HeimdallApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Before anything connects: certificates are checked by Android itself.
        HeimdallNative.initTls(this)
        // Keys, history and logs in the app's private folder; secrets in the Keystore-backed safe.
        uniffi.heimdall_mobile.setup(filesDir.path, SecretSafe(this))
        // The engine plays and records itself; the app takes focus and routes.
        uniffi.heimdall_mobile.useAudioRouting(PhoneAudio(this))
        Notifications.createChannels(this)
        // This phone's settings and the engine's audio ones, for the service and the screens.
        fail.terrible.dev.heimdall.settings.Phone.load(this)
        fail.terrible.dev.heimdall.settings.EngineAudio.load()
    }
}
