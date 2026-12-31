package com.snapsort.app.core.data.billing

/**
 * Minimal purchase facts the entitlement decision needs,
 * decoupled from the Play Billing types so the logic is unit
 * testable without a device or license testers.
 * [purchaseState] mirrors `Purchase.PurchaseState` values.
 */
data class PurchaseSnapshot(
    val productId: String,
    val purchaseState: Int,
    val isAcknowledged: Boolean,
    val purchaseToken: String
)

/**
 * Pure Pro entitlement evaluation over purchase snapshots.
 *
 * - Any PURCHASED snapshot for our product ⇒ Pro (acknowledged
 *   or not; unacknowledged tokens are returned for acknowledgement,
 *   which Play requires within 3 days or the purchase is refunded).
 * - PENDING with no purchased snapshot ⇒ not Pro yet, pending.
 * - No matching snapshots ⇒ expired/never purchased ⇒ not Pro.
 * Grace period needs no branch here: during Play-side grace the
 * renewal purchase still reports PURCHASED, so entitlement holds;
 * once Play stops reporting it, the empty result flips Pro off
 * while all user data stays untouched.
 */
object ProEntitlement {

    const val STATE_UNSPECIFIED = 0
    const val STATE_PURCHASED = 1
    const val STATE_PENDING = 2

    data class Result(
        val isPro: Boolean,
        val isPending: Boolean,
        val acknowledgeTokens: List<String>
    )

    fun evaluate(purchases: List<PurchaseSnapshot>, productId: String): Result {
        val ours = purchases.filter { it.productId == productId }
        val purchased = ours.filter { it.purchaseState == STATE_PURCHASED }
        val pending = ours.any { it.purchaseState == STATE_PENDING }
        return Result(
            isPro = purchased.isNotEmpty(),
            isPending = pending && purchased.isEmpty(),
            acknowledgeTokens = purchased
                .filter { !it.isAcknowledged }
                .map { it.purchaseToken }
        )
    }
}
