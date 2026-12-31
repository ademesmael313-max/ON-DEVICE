package com.snapsort.app.feature.paywall

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.domain.model.BillingState
import com.snapsort.app.domain.repository.BillingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Thin wrapper over [BillingRepository]: price, purchase,
 * restore, pending and error surfaces for PaywallScreen.
 * Entitlement stays in the repository (not here), so the
 * paywall never decides Pro itself.
 */
@HiltViewModel
class PaywallViewModel @Inject constructor(
    private val billingRepository: BillingRepository
) : ViewModel() {

    val state: StateFlow<BillingState> = billingRepository.state

    init {
        viewModelScope.launch { billingRepository.refresh() }
    }

    fun purchase(activity: Activity) {
        viewModelScope.launch { billingRepository.launchPurchase(activity) }
    }

    fun restore() {
        viewModelScope.launch { billingRepository.restorePurchases() }
    }

    /** Error is surfaced by the UI once, then cleared via repository refresh. */
    fun clearError() {
        viewModelScope.launch { billingRepository.refresh() }
    }
}
