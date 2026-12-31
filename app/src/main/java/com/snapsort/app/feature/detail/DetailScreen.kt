@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.feature.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaAccessState
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.ui.UiState
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.MediaAccessBanner
import com.snapsort.app.core.ui.components.TagChip
import com.snapsort.app.core.ui.components.rememberMediaAccessState
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.Color
import com.snapsort.app.core.ui.theme.MotionSprings
import com.snapsort.app.core.ui.theme.isReducedMotion
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.domain.model.ExtractedField
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.ExtractedFieldType
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.model.Tag
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Screenshot detail: shared-element hero from the source grid,
 * pinch + double-tap zoom, swipe between neighbouring items
 * (the pager's ids come from the grid that opened us), quick
 * copy/share/favorite actions, and a bottom sheet with extracted
 * fields (one-tap copy / open link / open in maps), tags, and the
 * full OCR text with search-match highlighting.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fields by viewModel.fields.collectAsStateWithLifecycle()
    val lines by viewModel.lines.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val requestedBefore by viewModel.mediaPermissionRequested.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.app_name)
    val shareChooserTitle = stringResource(R.string.detail_share_description)

    var requestedThisSession by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        requestedThisSession = true
        viewModel.markMediaPermissionRequested()
    }
    val accessState = rememberMediaAccessState(
        hasRequestedBefore = requestedBefore || requestedThisSession
    )

    var showSheet by remember { mutableStateOf(false) }
    val screenshotIds = viewModel.pageIds
    val initialPage = screenshotIds.indexOf(viewModel.route.screenshotId).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { screenshotIds.size }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            screenshotIds.getOrNull(page)?.let { viewModel.setCurrentId(it) }
        }
    }

    val currentScreenshot = (uiState as? UiState.Content)?.data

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
                },
                actions = {
                    if (currentScreenshot != null) {
                        IconButton(
                            onClick = viewModel::toggleFavorite,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (currentScreenshot.isFavorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Filled.FavoriteBorder
                                },
                                contentDescription = stringResource(
                                    if (currentScreenshot.isFavorite) {
                                        R.string.detail_favorite_remove
                                    } else {
                                        R.string.detail_favorite_add
                                    }
                                )
                            )
                        }
                        IconButton(
                            onClick = {
                                shareScreenshot(context, shareChooserTitle, currentScreenshot.contentUri)
                            },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.detail_share_description)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (accessState != MediaAccessState.FULL) {
                MediaAccessBanner(
                    accessState = accessState,
                    hasRequestedBefore = requestedBefore || requestedThisSession,
                    onGrant = {
                        requestedThisSession = true
                        permissionLauncher.launch(MediaPermission.permissionsToRequest())
                    },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                )
            }

            when (val state = uiState) {
                UiState.Loading -> {
                    val loadingDescription = stringResource(R.string.detail_loading)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics {
                                contentDescription = loadingDescription
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    val isNotFound = state.messageRes == R.string.detail_not_found_message
                    EmptyState(
                        icon = Icons.Filled.ErrorOutline,
                        iconContentDescription = stringResource(
                            if (isNotFound) R.string.detail_not_found_title else R.string.detail_title
                        ),
                        title = stringResource(
                            if (isNotFound) R.string.detail_not_found_title else R.string.detail_title
                        ),
                        message = stringResource(state.messageRes),
                        actionLabel = stringResource(R.string.common_back),
                        onAction = onBack
                    )
                }
                UiState.Empty -> {
                    EmptyState(
                        icon = Icons.Filled.ErrorOutline,
                        iconContentDescription = stringResource(R.string.detail_not_found_title),
                        title = stringResource(R.string.detail_not_found_title),
                        message = stringResource(R.string.detail_not_found_message),
                        actionLabel = stringResource(R.string.common_back),
                        onAction = onBack
                    )
                }
                is UiState.Content -> {
                    val screenshot = state.data
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                key = { page -> screenshotIds[page] },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) { page ->
                                val pageId = screenshotIds[page]
                                DetailPage(
                                    screenshotId = pageId,
                                    isInitialPage = pageId == viewModel.route.screenshotId,
                                    highlightLines = if (pageId == screenshot.id) {
                                        highlightQueryLines(lines, viewModel.highlightQuery)
                                    } else {
                                        emptyList()
                                    },
                                    viewModel = viewModel,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    horizontal = Spacing.Screen,
                                    vertical = Spacing.Sm
                                )
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.detail_position,
                                        pagerState.currentPage + 1,
                                        screenshotIds.size
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = { copyText(context, clipLabel, screenshot.ocrText) },
                                    enabled = screenshot.ocrText.isNotBlank(),
                                    modifier = Modifier.sizeIn(
                                        minWidth = 48.dp,
                                        minHeight = 48.dp
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.sizeIn(maxWidth = 18.dp, maxHeight = 18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.Xs))
                                    Text(text = stringResource(R.string.detail_copy_text))
                                }
                                Button(
                                    onClick = { showSheet = true },
                                    modifier = Modifier.sizeIn(
                                        minWidth = 48.dp,
                                        minHeight = 48.dp
                                    )
                                ) {
                                    Text(text = stringResource(R.string.detail_details_button))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet && currentScreenshot != null) {
        DetailBottomSheet(
            screenshot = currentScreenshot,
            fields = fields,
            tags = tags,
            highlightQuery = viewModel.highlightQuery,
            onDismiss = { showSheet = false },
            onAddTag = viewModel::addTag,
            onRemoveTag = viewModel::removeTag
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun DetailPage(
    screenshotId: Long,
    isInitialPage: Boolean,
    highlightLines: List<OcrLine>,
    viewModel: DetailViewModel,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    val screenshot by produceState<Screenshot?>(initialValue = null, key1 = screenshotId) {
        value = viewModel.screenshotFor(screenshotId)
    }
    val current = screenshot
    if (current == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var heroModifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surfaceVariant)
    if (isInitialPage && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            heroModifier = heroModifier.sharedElement(
                sharedContentState = rememberSharedContentState(
                    key = screenshotSharedElementKey(screenshotId)
                ),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }

    ZoomableImage(
        model = current.contentUri,
        contentDescription = stringResource(R.string.detail_title),
        highlightLines = highlightLines,
        originalWidth = current.width,
        originalHeight = current.height,
        modifier = heroModifier
    )
}

/**
 * Full-size image with pinch zoom/pan and double-tap zoom toggle.
 * Double-tap scale animates with the design-system spring, or
 * snaps instantly under reduced motion. Pan follows fingers 1:1.
 *
 * Gesture ownership vs. the surrounding HorizontalPager: pinch
 * (two fingers) is always consumed here; single-finger pan is
 * consumed only while zoomed in. At scale 1 the events are left
 * unconsumed so the pager owns horizontal swipes between items.
 * (The stock `transformable` modifier consumes pans even at
 * scale 1, which starves the pager — hence the hand-rolled
 * detector below.)
 */
@Composable
private fun ZoomableImage(
    model: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    highlightLines: List<OcrLine> = emptyList(),
    originalWidth: Int = 0,
    originalHeight: Int = 0
) {
    var scaleTarget by remember(model) { mutableStateOf(1f) }
    var offsetTarget by remember(model) { mutableStateOf(Offset.Zero) }
    val reducedMotion = isReducedMotion
    val scale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = if (reducedMotion) snap() else MotionSprings.gentle(),
        label = "zoomScale"
    )
    val offset by animateOffsetAsState(
        targetValue = offsetTarget,
        animationSpec = snap(),
        label = "zoomOffset"
    )

    val highlightColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .pointerInput(model) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scaleTarget > 1f) {
                            scaleTarget = 1f
                            offsetTarget = Offset.Zero
                        } else {
                            scaleTarget = 2.5f
                        }
                    }
                )
            }
            .pointerInput(model) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                            .changes.firstOrNull { it.changedToDown() }
                            ?: continue
                        var previousCentroid: Offset? = null
                        var previousDistance: Float? = null
                        var gestureActive = true
                        while (gestureActive) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val changes = event.changes
                            val pressed = changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                gestureActive = false
                                break
                            }
                            if (pressed.size >= 2) {
                                // Pinch: zoom around the centroid drift.
                                val first = pressed[0].position
                                val second = pressed[1].position
                                val centroid = (first + second) / 2f
                                val distance = (first - second).getDistance()
                                val zoomChange = previousDistance?.let { previous ->
                                    if (previous > 0f) distance / previous else 1f
                                } ?: 1f
                                val panChange = previousCentroid
                                    ?.let { centroid - it } ?: Offset.Zero
                                scaleTarget =
                                    (scaleTarget * zoomChange).coerceIn(1f, 5f)
                                offsetTarget = if (scaleTarget <= 1f) {
                                    Offset.Zero
                                } else {
                                    offsetTarget + panChange
                                }
                                previousCentroid = centroid
                                previousDistance = distance
                                changes.forEach { it.consume() }
                            } else {
                                // Single finger: reset pinch tracking so
                                // a later pinch starts without a jump.
                                previousCentroid = null
                                previousDistance = null
                                if (scaleTarget > 1f) {
                                    val change = pressed[0]
                                    offsetTarget +=
                                        change.position - change.previousPosition
                                    change.consume()
                                }
                                // At scale 1: do not consume — the
                                // HorizontalPager owns this swipe.
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
        if (highlightLines.isNotEmpty() && originalWidth > 0 && originalHeight > 0) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            ) {
                val fitScale = minOf(
                    size.width / originalWidth.toFloat(),
                    size.height / originalHeight.toFloat()
                )
                if (fitScale > 0f) {
                    val originX = (size.width - originalWidth * fitScale) / 2f
                    val originY = (size.height - originalHeight * fitScale) / 2f
                    for (line in highlightLines) {
                        val box = line.boundingBox
                        val topLeft = Offset(
                            originX + box.left * fitScale,
                            originY + box.top * fitScale
                        )
                        val rectSize = Size(
                            (box.right - box.left) * fitScale,
                            (box.bottom - box.top) * fitScale
                        )
                        drawRect(
                            color = highlightColor.copy(alpha = 0.30f),
                            topLeft = topLeft,
                            size = rectSize
                        )
                        drawRect(
                            color = highlightColor,
                            topLeft = topLeft,
                            size = rectSize,
                            style = Stroke(width = 3f)
                        )
                    }
                }
            }
        }
    }
}

/** OCR lines whose text contains the search query (for image highlight boxes). */
private fun highlightQueryLines(lines: List<OcrLine>, query: String?): List<OcrLine> {
    val needle = query?.trim().orEmpty()
    if (needle.isEmpty()) return emptyList()
    return lines.filter { it.text.contains(needle, ignoreCase = true) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailBottomSheet(
    screenshot: Screenshot,
    fields: List<ExtractedField>,
    tags: List<Tag>,
    highlightQuery: String?,
    onDismiss: () -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (Long) -> Unit
) {
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.app_name)
    var newTagName by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Screen, vertical = Spacing.Sm)
        ) {
            val dateFormat = remember(screenshot.id) {
                SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
            }
            Text(
                text = dateFormat.format(Date(screenshot.dateTakenMillis)),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = screenshot.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (screenshot.isNeedsReview) {
                Text(
                    text = stringResource(R.string.detail_needs_review_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = Spacing.Xs)
                )
            }

            Spacer(modifier = Modifier.height(Spacing.Lg))
            Text(
                text = stringResource(R.string.detail_fields_title),
                style = MaterialTheme.typography.titleSmall
            )
            if (fields.isEmpty()) {
                Text(
                    text = stringResource(R.string.detail_no_fields),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.Xs)
                )
            } else {
                fields.forEach { field ->
                    FieldRow(
                        field = field,
                        onCopy = { copyText(context, clipLabel, field.value) },
                        onOpenLink = { openUrl(context, field.value) },
                        onOpenInMaps = { openInMaps(context, field.value) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.Lg))
            Text(
                text = stringResource(R.string.detail_tags_title),
                style = MaterialTheme.typography.titleSmall
            )
            if (tags.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.Sm)
                ) {
                    items(items = tags, key = { tag -> tag.id }) { tag ->
                        val removeTagDescription = stringResource(
                            R.string.detail_tag_remove,
                            tag.name
                        )
                        TagChip(
                            label = tag.name,
                            color = Color(tag.colorArgb),
                            onClick = { onRemoveTag(tag.id) },
                            modifier = Modifier.semantics {
                                contentDescription = removeTagDescription
                            }
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.padding(top = Spacing.Sm)
            ) {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text(text = stringResource(R.string.detail_tag_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        onAddTag(newTagName)
                        newTagName = ""
                    },
                    enabled = newTagName.isNotBlank(),
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.common_add))
                }
            }

            Spacer(modifier = Modifier.height(Spacing.Lg))
            Text(
                text = stringResource(R.string.detail_text_title),
                style = MaterialTheme.typography.titleSmall
            )
            if (screenshot.ocrText.isBlank()) {
                Text(
                    text = stringResource(R.string.detail_no_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.Xs)
                )
            } else {
                SelectionContainer {
                    Text(
                        text = highlightedText(
                            screenshot.ocrText,
                            highlightQuery,
                            MaterialTheme.colorScheme.primaryContainer
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = Spacing.Sm, bottom = Spacing.Xl)
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldRow(
    field: ExtractedField,
    onCopy: () -> Unit,
    onOpenLink: () -> Unit,
    onOpenInMaps: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.Xs)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(fieldTypeLabelRes(field.type)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = field.value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
        if (field.type == ExtractedFieldType.ADDRESS) {
            IconButton(
                onClick = onOpenInMaps,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = stringResource(R.string.detail_open_in_maps)
                )
            }
        }
        if (field.type == ExtractedFieldType.URL) {
            IconButton(
                onClick = onOpenLink,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.detail_open_link)
                )
            }
        }
        IconButton(
            onClick = onCopy,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = stringResource(R.string.detail_copy_value, field.value)
            )
        }
    }
}

private fun fieldTypeLabelRes(type: ExtractedFieldType): Int = when (type) {
    ExtractedFieldType.AMOUNT -> R.string.detail_field_amount
    ExtractedFieldType.ADDRESS -> R.string.detail_field_address
    ExtractedFieldType.DATE -> R.string.detail_field_date
    ExtractedFieldType.PHONE_NUMBER -> R.string.detail_field_phone
    ExtractedFieldType.TRANSACTION_ID -> R.string.detail_field_transaction_id
    ExtractedFieldType.URL -> R.string.detail_field_url
    ExtractedFieldType.EMAIL -> R.string.detail_field_email
    ExtractedFieldType.OTHER -> R.string.detail_field_other
}

/** OCR text with case-insensitive matches of [query] highlighted. */
private fun highlightedText(text: String, query: String?, highlightColor: Color) =
    buildAnnotatedString {
        val needle = query?.trim().orEmpty()
        if (needle.isEmpty()) {
            append(text)
            return@buildAnnotatedString
        }
        val loweredText = text.lowercase()
        val loweredNeedle = needle.lowercase()
        var fromIndex = 0
        while (true) {
            val found = loweredText.indexOf(loweredNeedle, fromIndex)
            if (found < 0) {
                append(text.substring(fromIndex))
                break
            }
            append(text.substring(fromIndex, found))
            withStyle(SpanStyle(background = highlightColor)) {
                append(text.substring(found, found + needle.length))
            }
            fromIndex = found + needle.length
            if (fromIndex >= text.length) break
        }
    }

private fun copyText(context: Context, clipLabel: String, text: String) {
    if (text.isBlank()) return
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(clipLabel, text))
    Toast.makeText(context, R.string.detail_copied, Toast.LENGTH_SHORT).show()
}

private fun shareScreenshot(context: Context, chooserTitle: String, contentUri: String) {
    val uri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, chooserTitle)
        )
    }
}

private fun openUrl(context: Context, rawUrl: String) {
    val target = if (rawUrl.startsWith("http")) rawUrl else "https://$rawUrl"
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
    }
}

private fun openInMaps(context: Context, address: String) {
    val geoUri = Uri.parse("geo:0,0?q=${Uri.encode(address)}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
    }
}
