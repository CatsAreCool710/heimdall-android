// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldPaneScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.adaptive.layout.R as AdaptiveR

/**
 * [base], with the list-and-detail layout's own names for its panes, "Primary pane" and
 * "Secondary pane", reading [title]. The layout takes them from the context's resources, and a
 * screen reader says a pane's name as it appears and as it's reached; it offers no other way to
 * name one. (Heidrun names its suggestions pop-up the same way.)
 */
private class PaneNamedContext(base: Context, title: String) : ContextWrapper(base) {
    private val generic = setOf(
        AdaptiveR.string.m3_adaptive_default_pane_title_primary,
        AdaptiveR.string.m3_adaptive_default_pane_title_secondary,
        AdaptiveR.string.m3_adaptive_default_pane_title_tertiary,
    )

    @Suppress("DEPRECATION") // The only way to make Resources answering for a few strings.
    private val named = object : Resources(base.resources.assets, base.resources.displayMetrics, base.resources.configuration) {
        override fun getText(id: Int): CharSequence = if (id in generic) title else super.getText(id)
        override fun getString(id: Int): String = if (id in generic) title else super.getString(id)
    }

    override fun getResources(): Resources = named
}

/**
 * The scaffold's [AnimatedPane], named [title] for a screen reader rather than by its place.
 * Only the pane sees the renamed context; [content] has the app's own.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun ThreePaneScaffoldPaneScope.NamedPane(title: String, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val named = remember(ctx, title) { PaneNamedContext(ctx, title) }
    CompositionLocalProvider(LocalContext provides named) {
        AnimatedPane {
            CompositionLocalProvider(LocalContext provides ctx) { content() }
        }
    }
}
