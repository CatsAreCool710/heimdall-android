// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui.kit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R

/**
 * A screen of pages, as Settings and Admin are: Back first, then [title] as a heading, then the
 * page. Each [page] gets a scroll of its own, so one opens at its top. Android's Back does [back].
 */
@Composable
fun PagedScreen(title: String, page: Any?, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler { back() }
    Scaffold { padding ->
        key(page) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KitButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = stringResource(R.string.back), style = ButtonStyle.TEXT, onClick = back)
                Heading(title, style = MaterialTheme.typography.headlineSmall)
                content()
            }
        }
    }
}
