package com.snapsort.app.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.snapsort.app.R
import com.snapsort.app.domain.model.Screenshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Grid cell for a screenshot. Loads the MediaStore URI with Coil;
 * no bitmap work happens on the main thread beyond composition.
 * Phase 1 renders display-only cells; [onClick] is null until the
 * detail screen lands in Phase 3, when cells become buttons.
 */
@Composable
fun ScreenshotGridItem(
    screenshot: Screenshot,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val dateLabel = rememberDateLabel(screenshot.dateTakenMillis)
    val baseModifier = modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(RoundedCornerShape(12.dp))
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
    val clickableModifier = if (onClick != null) {
        baseModifier.clickable(
            role = Role.Button,
            onClickLabel = stringResource(R.string.home_screenshot_description, dateLabel),
            onClick = onClick
        )
    } else {
        baseModifier
    }
    Surface(
        modifier = clickableModifier,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        AsyncImage(
            model = screenshot.contentUri,
            contentDescription = stringResource(
                R.string.home_screenshot_description,
                dateLabel
            ),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun rememberDateLabel(millis: Long): String {
    val format = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return format.format(Date(millis))
}
