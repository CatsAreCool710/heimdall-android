// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.engine.Connection
import fail.terrible.dev.heimdall.engine.Target
import fail.terrible.dev.heimdall.settings.Phone
import fail.terrible.dev.heimdall.ui.kit.rememberTellScreenReader
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.heimdall_mobile.TalkAction
import uniffi.heimdall_mobile.TalkKey

/**
 * The talk button, large, at the bottom: hold to talk, let go to stop; a quick double tap keeps
 * talking until the next press, as the desktop's talk key does (heimdall-core's talk latch).
 * With "press to start" chosen, each press starts or stops instead.
 *
 * Under TalkBack, double tap and hold holds it. A plain double tap starts a turn that stays on,
 * and double tapping again stops it, for readers and switch access that cannot hold; Start
 * talking and Stop talking are also its actions. The first press asks for the microphone.
 *
 * [name] is how the chosen conversation is read, or null when none is chosen.
 */
@Composable
fun TalkButton(target: Target?, name: String?, talking: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tell = rememberTellScreenReader()
    val key = remember { TalkKey() }
    val scope = rememberCoroutineScope()
    val waiting = remember { arrayOfNulls<Job>(1) }
    val nowTalking by rememberUpdatedState(talking)
    val phone by Phone.settings.collectAsState()
    val pressToStart by rememberUpdatedState(phone.pressToStart)
    val to by rememberUpdatedState(target)
    val micRefused = stringResource(R.string.talk_needs_microphone)
    val askForMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) tell(micRefused)
    }

    fun haveMic(): Boolean {
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) askForMic.launch(Manifest.permission.RECORD_AUDIO)
        return granted
    }

    fun act(action: TalkAction) {
        when (action) {
            TalkAction.START -> to?.let { if (haveMic()) Connection.talkStart(it) else key.reset() }
            TalkAction.STOP -> {
                waiting[0]?.cancel()
                key.reset()
                Connection.talkStop()
            }
            TalkAction.WAIT -> {
                waiting[0]?.cancel()
                waiting[0] = scope.launch {
                    delay(uniffi.heimdall_mobile.doubleTapMs().toLong())
                    act(key.waitOver())
                }
            }
            TalkAction.LOCK -> waiting[0]?.cancel()
            TalkAction.NOTHING -> {}
        }
    }

    // A turn ended some other way (refused, cut off): the next press starts afresh.
    LaunchedEffect(talking) { if (!talking) key.reset() }

    val label = when {
        target == null -> stringResource(R.string.talk_choose)
        talking -> stringResource(R.string.talk_talking_to, name.orEmpty())
        else -> stringResource(R.string.talk_to, name.orEmpty())
    }
    val startLabel = stringResource(R.string.talk_start)
    val stopLabel = stringResource(R.string.talk_stop)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .padding(16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (talking) colors.error else if (target == null) colors.surfaceVariant else colors.primary)
            .pointerInput(target != null) {
                if (target == null) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown()
                    if (pressToStart) {
                        // Press to start, press again to stop; letting go does nothing.
                        act(if (nowTalking) TalkAction.STOP else TalkAction.START)
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    act(key.down(false, nowTalking))
                    waitForUpOrCancellation()
                    act(key.up(false))
                }
            }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (target == null) {
                    disabled()
                } else {
                    onClick {
                        if (nowTalking) act(TalkAction.STOP) else act(TalkAction.START)
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(startLabel) { act(TalkAction.START); true },
                        CustomAccessibilityAction(stopLabel) { act(TalkAction.STOP); true },
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = if (talking) colors.onError else if (target == null) colors.onSurfaceVariant else colors.onPrimary,
        )
    }
}
