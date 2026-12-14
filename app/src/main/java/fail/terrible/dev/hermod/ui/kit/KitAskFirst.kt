// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * A button for something that acts on other people or cannot be taken back: it asks first, with
 * [question] saying what will happen, and does [onConfirm] only on yes.
 */
@Composable
fun AskFirstButton(
    label: String,
    question: String,
    onConfirm: () -> Unit,
    icon: ImageVector? = null,
    description: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = true,
    /** The dialog's title, when not the button's [description] or [label]. */
    title: String? = null,
    /** The dialog's yes, when not the button's [label]. */
    confirmLabel: String? = null,
    style: ButtonStyle = ButtonStyle.OUTLINED,
    compact: Boolean = false,
) {
    var asking by remember { mutableStateOf(false) }
    KitButton(
        icon = icon, label = label, description = description, enabled = enabled,
        destructive = destructive, style = style, compact = compact, onClick = { asking = true },
    )
    if (asking) {
        ConfirmDialog(
            title = title ?: description ?: label,
            body = question,
            confirmLabel = confirmLabel ?: label,
            onConfirm = { asking = false; onConfirm() },
            onDismiss = { asking = false },
            destructive = destructive,
            icon = icon,
        )
    }
}
