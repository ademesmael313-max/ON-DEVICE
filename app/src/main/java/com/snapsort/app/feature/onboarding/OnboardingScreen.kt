package com.snapsort.app.feature.onboarding
import android.Manifest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.R
import androidx.compose.ui.platform.LocalContext
import com.snapsort.app.core.common.MediaAccessState
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.common.NotificationPermission
import com.snapsort.app.core.ui.components.AnimatedCounter
import com.snapsort.app.core.ui.components.PrimaryButton
import com.snapsort.app.core.ui.components.ScanProgressRing
import com.snapsort.app.core.ui.components.rememberMediaAccessState
import com.snapsort.app.core.ui.theme.CategoryColors
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.ScanState
import com.snapsort.app.feature.folders.folderIcon
import com.snapsort.app.feature.folders.folderTint
import kotlinx.coroutines.launch

private enum class OnboardingStep {
    PAGES,
    PRIVACY,
    FIRST_SCAN
}

/**
 * First-run flow, in trust-building order:
 * 1. three Canvas-art pages (chaos → on-device reading → tidy
 *    folders), skippable;
 * 2. a plain-language **privacy explanation before** the system
 *    permission dialog (Continue asks; Not now skips asking);
 * 3. a **live first scan** where found screenshots fly into
 *    folder chips — skippable onward to Home at any moment.
 * No instructions are needed: the scan runs itself and Browse is
 * always one tap away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    var step by remember { mutableStateOf(OnboardingStep.PAGES) }
    var requestedThisSession by remember { mutableStateOf(false) }
    val requestedBefore by viewModel.mediaPermissionRequested.collectAsStateWithLifecycle()
    val accessState = rememberMediaAccessState(
        hasRequestedBefore = requestedBefore || requestedThisSession
    )
    val hasAccess = accessState == MediaAccessState.FULL ||
        accessState == MediaAccessState.PARTIAL

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        requestedThisSession = true
        viewModel.markMediaPermissionRequested()
        step = OnboardingStep.FIRST_SCAN
    }

    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Declining only hides scan progress notifications. */ }

    LaunchedEffect(step) {
        if (step == OnboardingStep.FIRST_SCAN) {
            viewModel.startFirstScan()
            // First scan starting: ask for progress notifications
            // (API 33+). Independent of the media result above.
            if (NotificationPermission.shouldRequest(context)) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun finish() {
        viewModel.onFinished()
        onFinished()
    }

    when (step) {
        OnboardingStep.PAGES -> OnboardingPages(
            onSkip = { step = OnboardingStep.PRIVACY },
            onDone = { step = OnboardingStep.PRIVACY }
        )
        OnboardingStep.PRIVACY -> PrivacyStep(
            onContinue = {
                permissionLauncher.launch(MediaPermission.permissionsToRequest())
            },
            onNotNow = { step = OnboardingStep.FIRST_SCAN }
        )
        OnboardingStep.FIRST_SCAN -> FirstScanStep(
            hasAccess = hasAccess,
            viewModel = viewModel,
            onFinish = { finish() }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnboardingPages(
    onSkip: () -> Unit,
    onDone: () -> Unit
) {
    val pagerState = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.Screen)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.onboarding_skip))
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing.Sm)
            ) {
                when (page) {
                    0 -> ChaosArt()
                    1 -> ReadingArt()
                    else -> FoldersArt()
                }
                Spacer(modifier = Modifier.height(Spacing.Xl))
                Text(
                    text = stringResource(
                        when (page) {
                            0 -> R.string.onboarding_chaos_title
                            1 -> R.string.onboarding_read_title
                            else -> R.string.onboarding_tidy_title
                        }
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(Spacing.Sm))
                Text(
                    text = stringResource(
                        when (page) {
                            0 -> R.string.onboarding_chaos_description
                            1 -> R.string.onboarding_read_description
                            else -> R.string.onboarding_tidy_description
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.Md)
        ) {
            repeat(3) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = Spacing.Xs)
                        .size(if (selected) 10.dp else 8.dp)
                        .background(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape
                        )
                )
            }
        }

        PrimaryButton(
            text = stringResource(R.string.onboarding_next),
            onClick = {
                if (pagerState.currentPage >= 2) {
                    onDone()
                } else {
                    scope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                }
            }
        )
    }
}

@Composable
private fun PrivacyStep(
    onContinue: () -> Unit,
    onNotNow: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.Screen)
    ) {
        Spacer(modifier = Modifier.height(Spacing.Xxl))
        Box(
            modifier = Modifier
                .size(Spacing.Xxl + Spacing.Xxl)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Spacing.Xxl)
            )
        }
        Spacer(modifier = Modifier.height(Spacing.Lg))
        Text(
            text = stringResource(R.string.onboarding_privacy_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.Xl))

        PrivacyBullet(R.string.onboarding_privacy_bullet_device)
        PrivacyBullet(R.string.onboarding_privacy_bullet_never)
        PrivacyBullet(R.string.onboarding_privacy_bullet_control)

        Spacer(modifier = Modifier.height(Spacing.Xxl))
        PrimaryButton(
            text = stringResource(R.string.onboarding_privacy_continue),
            onClick = onContinue
        )
        Spacer(modifier = Modifier.height(Spacing.Sm))
        TextButton(
            onClick = onNotNow,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Text(text = stringResource(R.string.onboarding_privacy_not_now))
        }
    }
}

@Composable
private fun PrivacyBullet(textRes: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.Sm)
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(Spacing.Sm))
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun FirstScanStep(
    hasAccess: Boolean,
    viewModel: OnboardingViewModel,
    onFinish: () -> Unit
) {
    val totalFound by viewModel.totalFound.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()

    var tokens by remember { mutableStateOf<List<Int>>(emptyList()) }
    var nextToken by remember { mutableIntStateOf(0) }
    var lastCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(totalFound) {
        if (totalFound > lastCount) {
            val batch = (totalFound - lastCount).coerceAtMost(3)
            val newTokens = (0 until batch).map { nextToken++ }
            tokens = (tokens + newTokens).takeLast(12)
            lastCount = totalFound
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.Screen)
    ) {
        Text(
            text = stringResource(R.string.onboarding_scan_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.Lg))

        ScanProgressRing(
            progress = scanProgress.fraction,
            contentDescription = stringResource(
                R.string.gallery_scan_description,
                (scanProgress.fraction * 100).toInt()
            ),
            size = 104.dp
        )
        Spacer(modifier = Modifier.height(Spacing.Sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            AnimatedCounter(
                value = totalFound,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.onboarding_scan_found_suffix),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = when {
                !hasAccess -> stringResource(R.string.onboarding_scan_no_access)
                scanProgress.state == ScanState.SCANNING ||
                    scanProgress.state == ScanState.PROCESSING ->
                    stringResource(R.string.onboarding_scan_sorting)
                scanProgress.state == ScanState.COMPLETED ->
                    stringResource(R.string.onboarding_scan_done)
                else -> stringResource(R.string.onboarding_scan_sorting)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.Xs)
        )

        // Flying thumbnails: from the chaos pile into folder chips.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .padding(top = Spacing.Lg)
        ) {
            // The pile.
            PileCard(rotation = -10f, x = 6.dp, y = 26.dp)
            PileCard(rotation = 8f, x = 34.dp, y = 12.dp)
            PileCard(rotation = -4f, x = 20.dp, y = 44.dp)
            PileCard(rotation = 14f, x = 52.dp, y = 34.dp)

            tokens.forEach { token ->
                val targetFraction = 0.18f + 0.64f * (((token * 37) % 10) / 9f)
                FlyingThumbnail(
                    token = token,
                    startX = 40.dp,
                    startY = 40.dp,
                    endX = maxWidth * targetFraction,
                    endY = maxHeight * 0.82f,
                    onDone = { tokens = tokens - token }
                )
            }
        }

        if (folders.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = folders.take(8),
                    key = { folder: Folder -> folder.id }
                ) { folder ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.width(92.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = Spacing.Sm, horizontal = Spacing.Xs)
                        ) {
                            Icon(
                                imageVector = folderIcon(folder.iconName),
                                contentDescription = null,
                                tint = folderTint(folder.iconName, folder.id)
                            )
                            AnimatedCounter(
                                value = folder.screenshotCount,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(Spacing.Xl))
        }

        Spacer(modifier = Modifier.height(Spacing.Xl))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(
                onClick = onFinish,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.onboarding_skip))
            }
            Spacer(modifier = Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(R.string.onboarding_browse),
                onClick = onFinish,
                modifier = Modifier.width(180.dp)
            )
        }
    }
}

@Composable
private fun PileCard(rotation: Float, x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .offset(x = x, y = y)
            .size(width = 52.dp, height = 68.dp)
            .graphicsLayer { rotationZ = rotation }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun FlyingThumbnail(
    token: Int,
    startX: androidx.compose.ui.unit.Dp,
    startY: androidx.compose.ui.unit.Dp,
    endX: androidx.compose.ui.unit.Dp,
    endY: androidx.compose.ui.unit.Dp,
    onDone: () -> Unit
) {
    var progress by remember(token) { mutableStateOf(0f) }
    LaunchedEffect(token) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650)
        ) { value, _ -> progress = value }
        onDone()
    }
    val eased = 1f - (1f - progress) * (1f - progress)
    val x = startX + (endX - startX) * eased
    val lift = (kotlin.math.sin(progress * kotlin.math.PI.toFloat()) * 36).dp
    val y = startY + (endY - startY) * eased - lift
    val fade = if (progress > 0.8f) ((1f - progress) / 0.2f).coerceIn(0f, 1f) else 1f
    Surface(
        shape = MaterialTheme.shapes.small,
        color = CategoryColors.CustomPalette[token.mod(CategoryColors.CustomPalette.size)],
        modifier = Modifier
            .offset(x = x, y = y)
            .size(30.dp)
            .alpha(fade)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
