// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import android.content.Context

/**
 * The one call into the engine that is plain JNI rather than UniFFI: rustls-platform-verifier needs
 * the app's context to reach Android's certificate checks, and UniFFI cannot pass a JNI
 * environment. The engine's other calls are in the generated `uniffi.hermod_mobile` package.
 */
object HermodNative {
    init {
        System.loadLibrary("hermod_mobile")
    }

    /** Once, when the app starts, before any connection. */
    @JvmStatic
    external fun initTls(context: Context)
}
