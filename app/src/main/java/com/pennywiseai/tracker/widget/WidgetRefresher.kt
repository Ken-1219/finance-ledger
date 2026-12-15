package com.pennywiseai.tracker.widget

import android.content.Context

/**
 * Ledger has no home-screen widgets. The data layer still calls this after every
 * transaction change, so it stays as a no-op.
 * ponytail: no-op stub; delete it and its ~30 call sites in a later cleanup.
 */
object WidgetRefresher {
    @Suppress("UNUSED_PARAMETER")
    fun refreshTransactionWidgets(context: Context) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun refreshTrackingCheckup(context: Context) = Unit
}
