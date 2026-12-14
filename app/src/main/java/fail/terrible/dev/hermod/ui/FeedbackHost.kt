// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import fail.terrible.dev.hermod.ui.kit.FeedbackClearance
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import fail.terrible.dev.hermod.ui.kit.LocalFeedbackClearance
import kotlinx.coroutines.launch

/**
 * Gives [content] the kit's feedback, as Heidrun's root does: a snackbar, which Material reads as
 * a polite live region, above the controls a screen marks at its foot, else above the keyboard
 * and the system bar. A new one replaces the one showing.
 */
@Composable
fun FeedbackHost(content: @Composable () -> Unit) {
    val host = remember { SnackbarHostState() }
    val clearance = remember { FeedbackClearance() }
    val scope = rememberCoroutineScope()
    val feedback: (String) -> Unit = { text ->
        scope.launch {
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(text)
        }
    }
    var rootBottom by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { rootBottom = it.boundsInWindow().bottom }) {
        CompositionLocalProvider(LocalFeedback provides feedback, LocalFeedbackClearance provides clearance) {
            content()
        }
        val top = clearance.top
        SnackbarHost(
            host,
            Modifier.align(Alignment.BottomCenter).zIndex(10f).then(
                if (top != null) Modifier.padding(bottom = with(LocalDensity.current) { (rootBottom - top).coerceAtLeast(0f).toDp() })
                else Modifier.navigationBarsPadding().imePadding()
            ),
        )
    }
}
