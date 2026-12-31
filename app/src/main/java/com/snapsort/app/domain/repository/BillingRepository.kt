package com.snapsort.app.domain.repository

import android.app.Activity
import com.snapsort.app.domain.model.BillingState
import kotlinx.coroutines.flow.StateFlow

/**
 * Google Play subscription access for SnapSort Pro.
 *
 * Entitlement rules live here, not in UI: features check
 * [currentIsPro] (hot-path safe, persisted last-known value
 * included) or observe [state]. Expiry only flips the flag —
 * user data created while Pro (rules, exports, filings) is
 * never removed or locked away.
 */
interface BillingRepository {

    val state: StateFlow<BillingState>

    /** True when Pro is currently active (live state or persisted last-known). */
    suspend fun currentIsPro(): Boolean

    /** Launches the Play purchase flow for the monthly subscription. */
    suspend fun launchPurchase(activity: Activity)

    /** Re-queries Play for an existing subscription (restore after reinstall/upgrade). */
    suspend fun restorePurchases()

    /** Reconnects if needed, then refreshes price + entitlement. */
    suspend fun refresh()
}
