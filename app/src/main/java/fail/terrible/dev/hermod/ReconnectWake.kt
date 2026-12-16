// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import fail.terrible.dev.hermod.engine.ConnectionState

/**
 * Keeps the phone awake for a while as the engine connects or reconnects, as Heidrun does for
 * each reconnect. With the screen off the phone sleeps, and the engine's pauses between tries
 * stop with it: a connection lost while asleep would wait for something else to wake the phone.
 *
 * Bounded: taken once for [HOLD_MS] when connecting starts, and not again until it has ended,
 * so a server that stays down does not keep the phone awake. The connected session needs no
 * wake lock: the server's keep-alives wake the phone, and it answers them.
 */
internal class ReconnectWake(
    private val acquire: (timeoutMs: Long) -> Unit,
    private val release: () -> Unit,
) {
    private var held = false

    /** Follows the connection's [phase]. */
    fun phase(phase: ConnectionState.Phase) {
        val connecting = phase == ConnectionState.Phase.CONNECTING || phase == ConnectionState.Phase.RECONNECTING
        if (connecting && !held) {
            acquire(HOLD_MS)
            held = true
        } else if (!connecting && held) {
            release()
            held = false
        }
    }

    /** Gives it back, as the service ends. */
    fun end() {
        if (held) release()
        held = false
    }

    companion object {
        /** The engine's first tries, 1, 2, 4, 8, 16 and 30 seconds apart, fit in a minute. */
        const val HOLD_MS = 60_000L
    }
}
