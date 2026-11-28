package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.bus.PetRockMood
import com.example.core.settings.BacksplashMode
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dynamic, non-hardcoded backsplash rendered behind the MEBOARD switchboard hero card.
 * - [BacksplashMode.LIVE_TELEMETRY]: Draws live compass-oriented topo rings & swarm pulse
 *   driven by the active `MaterialTheme.colorScheme` and live device sensors.
 * - [BacksplashMode.CUSTOM_PHOTO]: Renders the operator's own Photo-Picker image stored locally.
 * - [BacksplashMode.MINIMAL_SURFACE]: Zero-draw clean background for minimal RAM/visual load.
 */
@Composable
fun DynamicBacksplash(
    mode: BacksplashMode,
    customImagePath: String,
    azimuthDeg: Int,
    pitchDeg: Int,
    mood: PetRockMood,
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    when (mode) {
        BacksplashMode.CUSTOM_PHOTO -> {
            val bitmap = remember(customImagePath) {
                if (customImagePath.isNotBlank() && File(customImagePath).exists()) {
                    runCatching {
                        BitmapFactory.decodeFile(customImagePath)?.asImageBitmap()
                    }.getOrNull()
                } else {
                    null
                }
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Operator custom backsplash",
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                        .fillMaxSize()
                        .alpha(0.30f)
                        .testTag("dynamic_backsplash_photo")
                )
                return
            }
        }
        BacksplashMode.MINIMAL_SURFACE -> {
            return
        }
        BacksplashMode.LIVE_TELEMETRY -> Unit
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface

    val headingRad = Math.toRadians(azimuthDeg.toDouble())
    val pitchFactor = (pitchDeg.coerceIn(-45, 45) / 45f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("dynamic_backsplash_live")
    ) {
        val w = size.width
        val h = size.height
        val focalX = w * (0.76f + 0.08f * cos(headingRad).toFloat())
        val focalY = h * (0.42f + 0.14f * pitchFactor)

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (mood == PetRockMood.ALERT) primary.copy(alpha = 0.22f) else secondary.copy(alpha = 0.16f),
                    primary.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(focalX, focalY),
                radius = maxOf(w, h) * 0.72f
            )
        )

        // Dynamic horizon grid lines reacting gently to device pitch
        val stepPx = 28.dp.toPx()
        var y = stepPx
        while (y < h) {
            drawLine(
                color = outline.copy(alpha = 0.22f),
                start = Offset(0f, y + pitchFactor * 6f),
                end = Offset(w, y - pitchFactor * 6f),
                strokeWidth = 0.9.dp.toPx()
            )
            y += stepPx
        }

        // Dynamic compass contour rings anchored at sensor heading
        val baseR = minOf(w, h) * 0.24f
        for (ring in 1..3) {
            drawCircle(
                color = if (isOnline && ring == 2) secondary.copy(alpha = 0.28f) else outline.copy(alpha = 0.24f),
                radius = baseR * ring,
                center = Offset(focalX, focalY),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Subtle bearing vector tick from focal center
        val vecLen = baseR * 2.1f
        drawLine(
            color = primary.copy(alpha = 0.40f),
            start = Offset(focalX, focalY),
            end = Offset(
                focalX + vecLen * cos(headingRad).toFloat(),
                focalY + vecLen * sin(headingRad).toFloat()
            ),
            strokeWidth = 1.4.dp.toPx()
        )
        drawCircle(
            color = surface.copy(alpha = 0.65f),
            radius = 5.dp.toPx(),
            center = Offset(focalX, focalY)
        )
    }
}
