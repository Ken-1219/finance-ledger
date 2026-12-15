package com.pennywiseai.tracker.billing

import com.pennywiseai.tracker.core.entitlement.ProEntitlement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ledger has no paid tier: every feature is on. Kept as a type so the screens that
 * still read [isProEntitled] compile unchanged.
 * ponytail: constant gate; delete it and its readers' dead `!isPro` branches in the redesign.
 */
@Singleton
class EntitlementGate @Inject constructor() : ProEntitlement {
    override val resolvedProEntitlement: StateFlow<Boolean?> = MutableStateFlow(true)
    override val isProEntitled: StateFlow<Boolean> = MutableStateFlow(true)
}
