package com.snapsort.app.core.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.BillingState
import com.snapsort.app.domain.repository.BillingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Play Billing (library 9.x) subscription repository.
 *
 * Lifecycle: connect at construction, then query product details
 * (price from Play, never hardcoded) and active purchases on
 * every start/refresh. Purchase updates arrive via
 * [purchasesUpdatedListener]; PURCHASED entitlements are
 * acknowledged immediately (Play refunds unacknowledged
 * purchases after 3 days). Restore = re-querying active
 * subscriptions, which covers reinstalls and device switches.
 * Pending purchases (cash/bank transfer) never grant Pro until
 * Play reports PURCHASED. The client is app-lifetime; process
 * death is the disconnect path.
 */
@Singleton
class PlayBillingRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val userPreferencesRepository: UserPreferencesRepository
) : BillingRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(BillingState())
    override val state: StateFlow<BillingState> = _state.asStateFlow()

    @Volatile
    private var productDetails: ProductDetails? = null

    @Volatile
    private var offerToken: String? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) {
                    refreshPurchases()
                } else {
                    handlePurchases(purchases)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(isLoading = false) }
            }
            else -> {
                _state.update {
                    it.copy(isLoading = false, errorMessage = result.debugMessage)
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        // Instant last-known entitlement for gated hot paths
        // (OCR pipeline) while Play reconnects in the background.
        scope.launch {
            val stored = userPreferencesRepository.proActive.first()
            _state.update { if (it.isPro == stored) it else it.copy(isPro = stored) }
        }
        connect()
    }

    override suspend fun currentIsPro(): Boolean =
        _state.value.isPro || userPreferencesRepository.proActive.first()

    override suspend fun refresh() {
        withContext(Dispatchers.IO) {
            if (billingClient.isReady) {
                queryProductDetails()
                refreshPurchases()
            } else {
                connect()
            }
        }
    }

    override suspend fun restorePurchases() = refresh()

    override suspend fun launchPurchase(activity: Activity) {
        val details = productDetails
        val token = offerToken
        if (details == null || token == null) {
            refresh()
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(token)
                        .build()
                )
            )
            .build()
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        val result = billingClient.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(isLoading = false, errorMessage = result.debugMessage)
            }
        }
        // OK: the outcome (purchased/pending/canceled) arrives
        // through purchasesUpdatedListener.
    }

    private fun connect() {
        if (billingClient.isReady) {
            onConnected()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingServiceDisconnected() {
                _state.update {
                    it.copy(isBillingAvailable = false, isLoading = false)
                }
            }

            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.update { it.copy(isBillingAvailable = true) }
                    onConnected()
                } else {
                    _state.update {
                        it.copy(
                            isBillingAvailable = false,
                            isLoading = false,
                            errorMessage = result.debugMessage
                        )
                    }
                }
            }
        })
    }

    private fun onConnected() {
        queryProductDetails()
        refreshPurchases()
    }

    private fun queryProductDetails() {
        if (!billingClient.isReady) return
        val query = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT_ID)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(query))
            .build()
        billingClient.queryProductDetailsAsync(params) { result, queryResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = queryResult.productDetailsList.firstOrNull()
                productDetails = details
                val offer = details?.subscriptionOfferDetails
                    ?.firstOrNull { it.offerToken.isNotBlank() }
                offerToken = offer?.offerToken
                val price = offer?.pricingPhases?.pricingPhaseList
                    ?.firstOrNull()?.formattedPrice
                _state.update {
                    it.copy(
                        monthlyPrice = price ?: it.monthlyPrice,
                        errorMessage = if (details != null) null else it.errorMessage
                    )
                }
            } else {
                _state.update { it.copy(errorMessage = result.debugMessage) }
            }
        }
    }

    private fun refreshPurchases() {
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                // An empty list is a real answer: expired or never
                // purchased. handlePurchases flips entitlement off
                // (data on device is untouched by expiry).
                handlePurchases(purchases ?: emptyList())
            } else {
                _state.update { it.copy(errorMessage = result.debugMessage) }
            }
        }
    }

    private fun handlePurchases(
        purchases: List<com.android.billingclient.api.Purchase>
    ) {
        val snapshots = purchases.map { purchase ->
            PurchaseSnapshot(
                productId = purchase.productsList.firstOrNull()?.productId.orEmpty(),
                purchaseState = purchase.purchaseState,
                isAcknowledged = purchase.isAcknowledged,
                purchaseToken = purchase.purchaseToken
            )
        }
        val result = ProEntitlement.evaluate(snapshots, PRODUCT_ID)
        result.acknowledgeTokens.forEach { token ->
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(token)
                .build()
            billingClient.acknowledgePurchase(ackParams) { ackResult ->
                if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    _state.update { it.copy(errorMessage = ackResult.debugMessage) }
                }
            }
        }
        _state.update {
            it.copy(
                isPro = result.isPro,
                isPending = result.isPending,
                isLoading = false,
                errorMessage = null
            )
        }
        scope.launch { userPreferencesRepository.setProActive(result.isPro) }
    }

    companion object {
        /** Play Console subscription product id (monthly, auto-renewing). */
        const val PRODUCT_ID = "snapsort_pro_monthly"
    }
}
