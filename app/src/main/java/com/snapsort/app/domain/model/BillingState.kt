package com.snapsort.app.domain.model

/**
 * Snapshot of the Google Play subscription state for SnapSort Pro.
 *
 * [monthlyPrice] is the formatted price read from Play product
 * details (never hardcoded). [errorMessage] carries the Play
 * client's debug message for diagnostics; UI shows a generic
 * localized error whenever it is set and never renders it raw.
 * [isPro] is persisted locally as a last-known value and
 * re-verified against Play on start/refresh.
 */
data class BillingState(
    val isPro: Boolean = false,
    val isPending: Boolean = false,
    val isBillingAvailable: Boolean = false,
    val monthlyPrice: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)
