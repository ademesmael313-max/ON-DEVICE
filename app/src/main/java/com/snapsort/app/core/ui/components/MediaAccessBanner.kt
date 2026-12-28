package com.snapsort.app.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaAccessState
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.ui.theme.Spacing

/**
 * Shared photo-access banner (full / partial / denied /
 * permanently-denied copy) used across Home, Folder, and Detail.
 * Shown only when [accessState] is not FULL.
 */
@Composable
fun MediaAccessBanner(
    accessState: MediaAccessState,
    hasRequestedBefore: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (accessState == MediaAccessState.FULL) return
    val isPartial = accessState == MediaAccessState.PARTIAL
    val isPermanent = accessState == MediaAccessState.PERMANENTLY_DENIED
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.Screen),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(Spacing.Lg)) {
            Text(
                text = stringResource(
                    if (isPartial) {
                        R.string.home_permission_partial_title
                    } else {
                        R.string.home_permission_title
                    }
                ),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(Spacing.Xs))
            Text(
                text = stringResource(
                    when {
                        isPartial -> R.string.home_permission_partial_message
                        isPermanent || hasRequestedBefore ->
                            R.string.home_permission_denied_message
                        else -> R.string.home_permission_message
                    }
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(Spacing.Md))
            if (!isPermanent) {
                Button(
                    onClick = onGrant,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isPartial) {
                                R.string.home_permission_change
                            } else {
                                R.string.home_permission_grant
                            }
                        )
                    )
                }
            }
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.home_permission_open_settings))
            }
        }
    }
}

/**
 * Resolves the current [MediaAccessState], refreshed whenever the
 * screen resumes (e.g. returning from system Settings after
 * granting access). [hasRequestedBefore] comes from the persisted
 * "requested before" preference.
 */
@Composable
fun rememberMediaAccessState(hasRequestedBefore: Boolean): MediaAccessState {
    val context = LocalContext.current
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    val activity = remember(context) { MediaPermission.findActivity(context) }
    return remember(context, activity, resumeTick, hasRequestedBefore) {
        MediaPermission.accessState(
            context = context,
            shouldShowRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(
                    it,
                    MediaPermission.requiredPermission()
                )
            } ?: false,
            hasRequestedBefore = hasRequestedBefore
        )
    }
}
