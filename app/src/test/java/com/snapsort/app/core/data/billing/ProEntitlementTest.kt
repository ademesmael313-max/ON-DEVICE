package com.snapsort.app.core.data.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pro entitlement over purchase snapshots (mirrors the Play
 * license-tester accounts):
 * - PURCHASED (acknowledged or not) grants Pro; unacknowledged
 *   tokens must be acknowledged within 3 days or Play refunds.
 * - PENDING (cash/bank transfer) does not grant Pro yet.
 * - No matching purchase = expired/never bought: Pro off, but
 *   nothing about the user's data changes.
 * - Play-side grace period still reports PURCHASED, so Pro
 *   holds without any special case here.
 */
class ProEntitlementTest {

    private fun snapshot(
        productId: String = PRODUCT,
        purchaseState: Int = ProEntitlement.STATE_PURCHASED,
        isAcknowledged: Boolean = true,
        purchaseToken: String = "token"
    ) = PurchaseSnapshot(productId, purchaseState, isAcknowledged, purchaseToken)

    @Test
    fun `purchased and acknowledged grants Pro`() {
        val result = ProEntitlement.evaluate(listOf(snapshot()), PRODUCT)

        assertTrue(result.isPro)
        assertFalse(result.isPending)
        assertEquals(emptyList<String>(), result.acknowledgeTokens)
    }

    @Test
    fun `purchased but unacknowledged grants Pro and queues acknowledgement`() {
        val result = ProEntitlement.evaluate(
            listOf(snapshot(isAcknowledged = false, purchaseToken = "tok-1")),
            PRODUCT
        )

        assertTrue(result.isPro)
        assertEquals(listOf("tok-1"), result.acknowledgeTokens)
    }

    @Test
    fun `pending payment does not grant Pro yet`() {
        val result = ProEntitlement.evaluate(
            listOf(snapshot(purchaseState = ProEntitlement.STATE_PENDING)),
            PRODUCT
        )

        assertFalse(result.isPro)
        assertTrue(result.isPending)
        assertEquals(emptyList<String>(), result.acknowledgeTokens)
    }

    @Test
    fun `purchased renewal wins over an older pending snapshot`() {
        val result = ProEntitlement.evaluate(
            listOf(
                snapshot(purchaseState = ProEntitlement.STATE_PENDING),
                snapshot(purchaseToken = "renewed")
            ),
            PRODUCT
        )

        assertTrue(result.isPro)
        assertFalse(result.isPending)
    }

    @Test
    fun `empty result means expired or never purchased`() {
        val result = ProEntitlement.evaluate(emptyList(), PRODUCT)

        assertFalse(result.isPro)
        assertFalse(result.isPending)
        assertEquals(emptyList<String>(), result.acknowledgeTokens)
    }

    @Test
    fun `other products do not grant Pro`() {
        val result = ProEntitlement.evaluate(
            listOf(snapshot(productId = "some_other_product")),
            PRODUCT
        )

        assertFalse(result.isPro)
        assertFalse(result.isPending)
    }

    @Test
    fun `unspecified purchase state does not grant Pro`() {
        val result = ProEntitlement.evaluate(
            listOf(snapshot(purchaseState = ProEntitlement.STATE_UNSPECIFIED)),
            PRODUCT
        )

        assertFalse(result.isPro)
        assertFalse(result.isPending)
    }

    private companion object {
        const val PRODUCT = "snapsort_pro_monthly"
    }
}
