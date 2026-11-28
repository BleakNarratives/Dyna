package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom MEBOARD uppercase **`M`** crest emblem rendered via Jetpack Compose Canvas.
 * Replaces generic brand badges and ensures zero paper-airplane tropes.
 */
@Composable
fun MeboardMonogram(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 32.dp
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = MaterialTheme.colorScheme.outline
    val letterInk = MaterialTheme.colorScheme.onSurface
    val loadedRed = MaterialTheme.colorScheme.primary
    val lookoutLime = MaterialTheme.colorScheme.secondary

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .testTag("meboard_monogram_m")
            .semantics { contentDescription = "MEBOARD M emblem" }
    ) {
        val w = size.width
        val h = size.height
        val pad = w * 0.08f
        val corner = CornerRadius(w * 0.22f, w * 0.22f)

        // Beveled brown/black shield frame
        drawRoundRect(
            color = bgColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )
        drawRoundRect(
            color = borderColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Bold uppercase M silhouette
        val mPath = Path().apply {
            moveTo(w * 0.22f, h * 0.78f)
            lineTo(w * 0.22f, h * 0.24f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.78f, h * 0.24f)
            lineTo(w * 0.78f, h * 0.78f)
        }
        drawPath(
            path = mPath,
            color = letterInk,
            style = Stroke(
                width = (w * 0.13f).coerceAtLeast(2.4f),
                cap = StrokeCap.Square,
                join = StrokeJoin.Miter
            )
        )

        // Signal Red loaded action slash on left leg
        drawLine(
            color = loadedRed,
            start = Offset(w * 0.18f, h * 0.28f),
            end = Offset(w * 0.34f, h * 0.20f),
            strokeWidth = (w * 0.09f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )

        // Tactical Lime "look out" telemetry dot above apex
        drawCircle(
            color = lookoutLime,
            radius = (w * 0.07f).coerceAtLeast(1.6f),
            center = Offset(w * 0.50f, h * 0.23f + pad * 0.25f)
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.25f),
            radius = (w * 0.07f).coerceAtLeast(1.6f),
            center = Offset(w * 0.50f, h * 0.23f + pad * 0.25f),
            style = Stroke(width = 0.8f)
        )
    }
}
