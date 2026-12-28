package com.snapsort.app.feature.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.snapsort.app.core.ui.theme.CategoryColors
import com.snapsort.app.core.ui.theme.isReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Animated onboarding illustrations, hand-drawn with Compose
 * Canvas (no image assets). Animations freeze under reduced
 * motion (phase fixed mid-cycle) per the design system.
 */

@Composable
private fun rememberedPhase(durationMillis: Int): Float {
    val reducedMotion = isReducedMotion
    val transition = rememberInfiniteTransition(label = "onboardingArt")
    val animated by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    return if (reducedMotion) 0.42f else animated
}

/** Page 1: a chaotic pile of overlapping screenshots. */
@Composable
fun ChaosArt(modifier: Modifier = Modifier) {
    val cardColor = MaterialTheme.colorScheme.surfaceVariant
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val accent = MaterialTheme.colorScheme.primary
    val phase = rememberedPhase(7000)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        val cardW = size.width * 0.26f
        val cardH = size.height * 0.52f
        val positions = listOf(
            Triple(0.06f, 0.18f, -14f), Triple(0.30f, 0.05f, 9f),
            Triple(0.55f, 0.16f, -6f), Triple(0.78f, 0.08f, 13f),
            Triple(0.16f, 0.48f, 7f), Triple(0.42f, 0.40f, -11f),
            Triple(0.66f, 0.46f, 5f), Triple(0.28f, 0.68f, -4f),
            Triple(0.58f, 0.70f, 16f)
        )
        positions.forEachIndexed { index, (fx, fy, angle) ->
            val bob = sin((phase * 2 * PI) + index * 1.7).toFloat() * size.height * 0.012f
            val cx = size.width * fx + cardW / 2
            val cy = size.height * fy + cardH / 2 + bob
            withTransform({
                translate(cx, cy)
                rotate(angle)
            }) {
                drawMiniScreenshot(
                    topLeftAssert = Offset(-cardW / 2, -cardH / 2),
                    cardSize = Size(cardW, cardH),
                    fill = cardColor,
                    line = lineColor,
                    accent = if (index % 3 == 0) accent else lineColor.copy(alpha = 0.5f)
                )
            }
        }
    }
}

/** Page 2: on-device reading — a phone with a scanning beam. */
@Composable
fun ReadingArt(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    val phase = rememberedPhase(2800)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        val phoneW = size.width * 0.34f
        val phoneH = size.height * 0.86f
        val left = (size.width - phoneW) / 2
        val top = (size.height - phoneH) / 2

        // Phone body.
        drawRoundRect(
            color = primary.copy(alpha = 0.16f),
            topLeft = Offset(left, top),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = primary,
            topLeft = Offset(left, top),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(24f, 24f),
            style = Stroke(width = 5f)
        )
        // Notch.
        drawRoundRect(
            color = primary,
            topLeft = Offset(left + phoneW * 0.36f, top + 10f),
            size = Size(phoneW * 0.28f, 12f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // Text lines fade in as the beam passes them.
        val lines = 6
        val lineTop = top + phoneH * 0.22f
        val lineStep = phoneH * 0.11f
        for (i in 0 until lines) {
            val reveal = (phase * (lines + 1) - i).coerceIn(0f, 1f)
            if (reveal <= 0f) continue
            val shrink = 1f - (i % 3) * 0.22f
            drawRoundRect(
                color = line.copy(alpha = 0.25f + 0.75f * reveal),
                topLeft = Offset(left + phoneW * 0.14f, lineTop + i * lineStep),
                size = Size(phoneW * 0.72f * shrink, 10f),
                cornerRadius = CornerRadius(5f, 5f)
            )
        }

        // Scanning beam.
        val beamY = top + phoneH * 0.12f + phase * phoneH * 0.76f
        drawRect(
            color = primary.copy(alpha = 0.18f),
            topLeft = Offset(left + 8f, beamY - 26f),
            size = Size(phoneW - 16f, 52f)
        )
        drawLine(
            color = primary,
            start = Offset(left + 8f, beamY),
            end = Offset(left + phoneW - 8f, beamY),
            strokeWidth = 6f
        )

        // Success check badge once the scan completes.
        if (phase > 0.85f) {
            val cx = left + phoneW - 6f
            val cy = top + phoneH - 6f
            drawCircle(color = primary, radius = 30f, center = Offset(cx, cy))
            val check = Path().apply {
                moveTo(cx - 14f, cy + 1f)
                lineTo(cx - 4f, cy + 12f)
                lineTo(cx + 16f, cy - 12f)
            }
            drawPath(
                path = check,
                color = Color.White,
                style = Stroke(width = 7f)
            )
        }
    }
}

/** Page 3: tidy folders receiving sorted screenshots. */
@Composable
fun FoldersArt(modifier: Modifier = Modifier) {
    val phase = rememberedPhase(5200)
    val folderColors = listOf(CategoryColors.Receipts, CategoryColors.Transfers, CategoryColors.Addresses)
    val cardColor = CategoryColors.CustomPalette[0]

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        val folderW = size.width * 0.28f
        val folderH = size.height * 0.34f
        val folderTop = size.height * 0.58f
        val gap = (size.width - folderW * 3) / 4

        // Falling cards (loop per card).
        val cardW = folderW * 0.52f
        val cardH = folderH * 0.72f
        for (i in 0 until 6) {
            val local = (phase * 1.6f + i * 0.28f) % 1f
            val folderIndex = i % 3
            val targetX = gap + folderIndex * (folderW + gap) + folderW / 2 - cardW / 2
            val startY = -cardH - i * 6
            val endY = folderTop - cardH * 0.55f
            val eased = 1f - (1f - local) * (1f - local)
            val y = startY + (endY - startY) * eased
            val alpha = if (local > 0.92f) (1f - local) / 0.08f else 1f
            withTransform({
                translate(targetX + cardW / 2, y + cardH / 2)
                rotate(if (i % 2 == 0) -6f else 6f)
            }) {
                drawMiniScreenshot(
                    topLeftAssert = Offset(-cardW / 2, -cardH / 2),
                    cardSize = Size(cardW, cardH),
                    fill = cardColor.copy(alpha = alpha.coerceIn(0f, 1f)),
                    line = Color.White.copy(alpha = 0.75f * alpha.coerceIn(0f, 1f)),
                    accent = Color.White.copy(alpha = alpha.coerceIn(0f, 1f))
                )
            }
        }

        // Folders.
        for (index in 0 until 3) {
            val left = gap + index * (folderW + gap)
            val color = folderColors[index]
            // Tab.
            drawRoundRect(
                color = color,
                topLeft = Offset(left, folderTop - folderH * 0.18f),
                size = Size(folderW * 0.42f, folderH * 0.22f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            // Body.
            drawRoundRect(
                color = color,
                topLeft = Offset(left, folderTop),
                size = Size(folderW, folderH),
                cornerRadius = CornerRadius(16f, 16f)
            )
            // Label line.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(left + folderW * 0.16f, folderTop + folderH * 0.42f),
                size = Size(folderW * 0.55f, 10f),
                cornerRadius = CornerRadius(5f, 5f)
            )
        }
    }
}

/** Draws one stylized screenshot card (body + text lines + accent dot). */
private fun DrawScope.drawMiniScreenshot(
    topLeftAssert: Offset,
    cardSize: Size,
    fill: Color,
    line: Color,
    accent: Color
) {
    drawRoundRect(
        color = fill,
        topLeft = topLeftAssert,
        size = cardSize,
        cornerRadius = CornerRadius(16f, 16f)
    )
    drawRoundRect(
        color = line,
        topLeft = topLeftAssert,
        size = cardSize,
        cornerRadius = CornerRadius(16f, 16f),
        style = Stroke(width = 3f)
    )
    val insetX = cardSize.width * 0.16f
    drawCircle(
        color = accent,
        radius = cardSize.width * 0.09f,
        center = Offset(topLeftAssert.x + insetX + cardSize.width * 0.09f, topLeftAssert.y + cardSize.height * 0.18f)
    )
    for (row in 0 until 3) {
        val shrink = 1f - (row % 2) * 0.3f
        drawRoundRect(
            color = line,
            topLeft = Offset(
                topLeftAssert.x + insetX,
                topLeftAssert.y + cardSize.height * (0.42f + row * 0.17f)
            ),
            size = Size(cardSize.width * 0.68f * shrink, cardSize.height * 0.07f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}
