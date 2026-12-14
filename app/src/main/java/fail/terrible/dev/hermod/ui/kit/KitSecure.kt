// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui.kit

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/** How many shown secrets want the window kept off screenshots, so the last to go clears it. */
private var secureHolds = 0

/**
 * While shown, the screen is kept out of screenshots, screen recordings and the Recents preview:
 * for recovery words, login links and codes, and invitations. Dialogs inherit it from the window.
 * A screen reader still reads it.
 */
@Composable
fun KeepOffScreenshots() {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity) {
        if (secureHolds++ == 0) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (--secureHolds == 0) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
