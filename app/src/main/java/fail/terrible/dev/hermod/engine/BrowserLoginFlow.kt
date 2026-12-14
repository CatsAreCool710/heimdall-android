// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Logging in through the browser, as the desktop does: the server gives a code, the person opens
 * its page, logs in there (a passkey, a password manager, two-step verification) and approves the
 * same code, and Hermod logs in with what the engine got. The token never reaches the app.
 *
 * The engine's calls block, so [work] runs them off the main thread; tests run them at once.
 * When Stay logged in was off, the person is asked once the code is approved, since the browser's
 * own login is used up and only the one the server gives in exchange can be kept.
 */
class BrowserLoginFlow(
    private val begin: (server: String, address: String) -> Code,
    private val logIn: (code: Code, address: String, server: String, stay: Boolean) -> Unit,
    private val work: (() -> Unit) -> Unit,
) {
    /** One code from the server, as [uniffi.hermod_mobile.BrowserLogin] gives it. */
    interface Code {
        val userCode: String
        val page: String
        val expiresInSeconds: Long
        /** Blocks until the code is approved; throws with the engine's words otherwise. */
        fun finish()
        fun cancel()
    }

    sealed interface Step {
        data object Idle : Step
        data object Starting : Step
        data class Waiting(val userCode: String, val page: String, val minutes: Long) : Step
        data object AskStay : Step
        data class Failed(val message: String) : Step
    }

    private val mutableStep = MutableStateFlow<Step>(Step.Idle)
    val step: StateFlow<Step> = mutableStep.asStateFlow()

    private var generation = 0
    private var code: Code? = null
    private var address = ""
    private var server = ""

    /** Gets a code for [address] and waits for it to be approved. */
    @Synchronized
    fun start(address: String, server: String, stay: Boolean) {
        code?.cancel()
        val mine = ++generation
        this.address = address
        this.server = server
        code = null
        mutableStep.value = Step.Starting
        work {
            val got = try {
                begin(server, address)
            } catch (e: Exception) {
                fail(mine, e)
                return@work
            }
            if (!keep(mine, got)) return@work
            mutableStep.value = Step.Waiting(got.userCode, got.page, (got.expiresInSeconds + 59) / 60)
            try {
                got.finish()
            } catch (e: Exception) {
                fail(mine, e)
                return@work
            }
            approved(mine, got, stay)
        }
    }

    @Synchronized
    private fun keep(mine: Int, got: Code): Boolean {
        if (mine != generation) {
            got.cancel()
            return false
        }
        code = got
        return true
    }

    @Synchronized
    private fun fail(mine: Int, e: Exception) {
        if (mine != generation) return
        code = null
        mutableStep.value = Step.Failed(e.message?.trim().orEmpty().ifEmpty { "The browser login failed." })
    }

    @Synchronized
    private fun approved(mine: Int, got: Code, stay: Boolean) {
        if (mine != generation) return
        if (stay) {
            finishWith(got, true)
        } else {
            mutableStep.value = Step.AskStay
        }
    }

    /** The answer to "Stay logged in on this phone?", once the code is approved. */
    @Synchronized
    fun answerStay(stay: Boolean) {
        val got = code ?: return
        if (mutableStep.value != Step.AskStay) return
        finishWith(got, stay)
    }

    private fun finishWith(got: Code, stay: Boolean) {
        code = null
        generation++
        mutableStep.value = Step.Idle
        logIn(got, address, server, stay)
    }

    /** Stops waiting, or puts a failure away: back to the login form. */
    @Synchronized
    fun cancel() {
        generation++
        code?.cancel()
        code = null
        mutableStep.value = Step.Idle
    }
}
