package com.pennywiseai.tracker.presentation.paywall

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Ledger has no paid tier, so there is nothing to show: dismiss at once.
 * ponytail: kept so its 17 callers compile; remove with their dead branches in the redesign.
 */
@Composable
fun UpgradeSheet(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { onDismiss() }
}
