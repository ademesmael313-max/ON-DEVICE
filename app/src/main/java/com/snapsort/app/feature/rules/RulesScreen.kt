package com.snapsort.app.feature.rules

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.EmptyState

/**
 * Auto-sort rules destination (SnapSort Pro), reached from Settings
 * and from the paywall funnel. Phase 1 renders the empty state;
 * rule creation and evaluation arrive with the Pro phase.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.rules_title)) },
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
        }
    ) { padding ->
        EmptyState(
            icon = Icons.Filled.Rule,
            iconContentDescription = stringResource(R.string.rules_title),
            title = stringResource(R.string.rules_empty_title),
            message = stringResource(R.string.rules_empty_message),
            modifier = Modifier.padding(padding),
            actionLabel = stringResource(R.string.paywall_open),
            onAction = onOpenPaywall
        )
    }
}
