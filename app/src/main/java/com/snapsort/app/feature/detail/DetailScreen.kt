package com.snapsort.app.feature.detail

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import com.snapsort.app.core.ui.theme.Spacing

/**
 * Screenshot detail destination, reached by tapping a grid item on
 * Home or Search. The hero surface shares the thumbnail's element
 * (same [screenshotSharedElementKey]) so the thumbnail morphs into
 * this detail view. Phase 2 still renders the empty/detail art;
 * recognized text, tags and actions arrive in their phases.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    screenshotId: Long,
    onBack: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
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
        Column(modifier = Modifier.padding(padding)) {
            var heroModifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Screen, vertical = Spacing.Sm)
                .aspectRatio(4f / 3f)
                .clip(MaterialTheme.shapes.medium)
            if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    heroModifier = heroModifier.sharedElement(
                        sharedContentState = rememberSharedContentState(
                            key = screenshotSharedElementKey(screenshotId)
                        ),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                }
            }
            Surface(
                modifier = heroModifier,
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = stringResource(R.string.detail_title),
                        modifier = Modifier.size(Spacing.Xxl + Spacing.Lg),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                EmptyState(
                    icon = Icons.Filled.Image,
                    iconContentDescription = stringResource(R.string.detail_title),
                    title = stringResource(R.string.detail_title),
                    message = stringResource(R.string.detail_empty_message, screenshotId)
                )
            }
        }
    }
}
