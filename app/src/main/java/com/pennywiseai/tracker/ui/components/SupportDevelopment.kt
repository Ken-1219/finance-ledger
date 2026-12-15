package com.pennywiseai.tracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Ledger asks for no tips or support: dismiss at once.
 * ponytail: kept so its callers compile; remove with them in the redesign.
 */
@Composable
fun SupportDevelopmentDialog(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { onDismiss() }
}
