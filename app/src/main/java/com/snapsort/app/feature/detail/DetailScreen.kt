package com.snapsort.app.feature.detail

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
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
 * Screenshot detail destination, reached by tapping a grid item on
 * Home or Search. Phase 1 renders the empty state for the incoming
 * [screenshotId]; the full detail UI (image, recognized text, tags,
 * folder actions) arrives in its own phase.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    screenshotId: Long,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.detail_title)) },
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
            icon = Icons.Filled.Image,
            iconContentDescription = stringResource(R.string.detail_title),
            title = stringResource(R.string.detail_title),
            message = stringResource(R.string.detail_empty_message, screenshotId),
            modifier = Modifier.padding(padding)
        )
    }
}
