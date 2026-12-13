// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import fail.terrible.dev.heimdall.engine.BrowserLoginFlow.Step
import fail.terrible.dev.heimdall.ui.spokenCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserLoginFlowTest {
    private class FakeCode(private val approve: () -> Unit = {}) : BrowserLoginFlow.Code {
        override val userCode = "BCDF-GHJK"
        override val page = "https://heimdall.test/oauth/device?user_code=BCDF-GHJK"
        override val expiresInSeconds = 600L
        var canceled = false
        override fun finish() = approve()
        override fun cancel() { canceled = true }
    }

    private class Run(code: () -> BrowserLoginFlow.Code) {
        val logins = mutableListOf<Pair<String, Boolean>>()
        val steps = mutableListOf<Step>()
        val flow: BrowserLoginFlow = BrowserLoginFlow(
            begin = { _, _ -> code() },
            logIn = { _, address, _, stay -> logins += address to stay },
            work = { it() },
        )
    }

    @Test
    fun stayingLogsInOnceApproved() {
        val run = Run { FakeCode() }
        run.flow.start("kim@heimdall.test", "", stay = true)
        assertEquals(listOf("kim@heimdall.test" to true), run.logins)
        assertEquals(Step.Idle, run.flow.step.value)
    }

    @Test
    fun notStayingAsksOnceApproved() {
        val run = Run { FakeCode() }
        run.flow.start("kim@heimdall.test", "", stay = false)
        assertEquals(Step.AskStay, run.flow.step.value)
        assertTrue(run.logins.isEmpty())
        run.flow.answerStay(false)
        assertEquals(listOf("kim@heimdall.test" to false), run.logins)
        // Each code logs in once.
        run.flow.answerStay(true)
        assertEquals(1, run.logins.size)
    }

    @Test
    fun theCodeAndPageAreShownWhileWaiting() {
        lateinit var flow: BrowserLoginFlow
        var seen: Step? = null
        flow = BrowserLoginFlow(
            begin = { _, _ -> FakeCode { seen = flow.step.value } },
            logIn = { _, _, _, _ -> },
            work = { it() },
        )
        flow.start("kim@heimdall.test", "", stay = true)
        assertEquals(Step.Waiting("BCDF-GHJK", "https://heimdall.test/oauth/device?user_code=BCDF-GHJK", 10), seen)
    }

    @Test
    fun theEnginesWordsAreShownWhenItFails() {
        val run = Run { FakeCode { throw RuntimeException("The code expired.") } }
        run.flow.start("kim@heimdall.test", "", stay = true)
        assertEquals(Step.Failed("The code expired."), run.flow.step.value)
        assertTrue(run.logins.isEmpty())
        val noServer = Run { throw RuntimeException("No Heimdall server was found for heimdall.test.") }
        noServer.flow.start("kim@heimdall.test", "", stay = true)
        assertEquals(Step.Failed("No Heimdall server was found for heimdall.test."), noServer.flow.step.value)
    }

    @Test
    fun cancelingStopsWaitingAndNeverLogsIn() {
        lateinit var flow: BrowserLoginFlow
        val code = FakeCode { flow.cancel(); throw RuntimeException("Login canceled.") }
        val logins = mutableListOf<Boolean>()
        flow = BrowserLoginFlow(begin = { _, _ -> code }, logIn = { _, _, _, stay -> logins += stay }, work = { it() })
        flow.start("kim@heimdall.test", "", stay = true)
        assertTrue(code.canceled)
        assertEquals(Step.Idle, flow.step.value)
        assertTrue(logins.isEmpty())
    }

    @Test
    fun codesAreReadACharacterAtATime() {
        assertEquals("B C D F - G H J K", spokenCode("BCDF-GHJK"))
    }
}
