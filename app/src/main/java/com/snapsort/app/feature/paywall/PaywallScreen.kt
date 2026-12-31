package com.snapsort.app.feature.paywall

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.PrimaryButton
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.core.ui.theme.pressScale

/**
 * SnapSort Pro paywall.
 *
 * Price comes from Play product details (null until loaded —
 * never estimated). One primary action: purchase or, while Pro,
 * restore. The screen is always dismissible (48dp back button;
 * dialogs cancel explicitly). Pending cash/bank-transfer
 * payments show an explainer; errors show a generic message
 * (Billing debug text is never rendered).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val proActiveMessage = stringResource(R.string.paywall_active_message)
    val errorMessage = stringResource(R.string.paywall_error_message)
    var showPendingDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        when {
            state.isPro -> {
                snackbarHostState.showSnackbar(
                    proActiveMessage
                )
                onBack()
            }
            state.isPending -> {
                showPendingDialog = true
            }
            state.errorMessage != null -> {
                snackbarHostState.showSnackbar(
                    errorMessage
                )
                viewModel.clearError()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.paywall_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = Spacing.Screen)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(Spacing.Xxl))
            Icon(
                imageVector = Icons.Filled.WorkspacePremium,
                contentDescription = stringResource(R.string.paywall_title),
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(Spacing.Lg))
            Text(
                text = stringResource(R.string.paywall_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.Sm))
            Text(
                text = stringResource(R.string.pro_message),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(Spacing.Xl))
            ProFeatureRow(text = stringResource(R.string.pro_feature_rules))
            ProFeatureRow(text = stringResource(R.string.pro_feature_pdf))

            Spacer(modifier = Modifier.height(Spacing.Xxl))
            val monthlyPrice = state.monthlyPrice
            if (monthlyPrice != null) {
                Text(
                    text = stringResource(R.string.paywall_price, monthlyPrice),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.paywall_renewal),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(Spacing.Lg))
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp)
                )
            } else {
                PrimaryButton(
                    text = stringResource(R.string.paywall_subscribe),
                    onClick = {
                        val activity = context as? Activity
                        if (activity != null) {
                            viewModel.purchase(activity)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.monthlyPrice != null && state.isBillingAvailable
                )
                Spacer(modifier = Modifier.height(Spacing.Sm))
                TextButton(
                    onClick = { viewModel.restore() },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.paywall_restore))
                }
            }

            Spacer(modifier = Modifier.height(Spacing.Sm))
            Text(
                text = stringResource(R.string.paywall_cancel_info),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.paywall_terms),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.Xxl))
        }
    }

    if (showPendingDialog) {
        AlertDialog(
            onDismissRequest = { showPendingDialog = false },
            title = { Text(text = stringResource(R.string.paywall_pending_title)) },
            text = { Text(text = stringResource(R.string.paywall_pending_message)) },
            confirmButton = {
                TextButton(
                    onClick = { showPendingDialog = false },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.pro_dismiss))
                }
            }
        )
    }
}

@Composable
private fun ProFeatureRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.size(Spacing.Md))
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}
