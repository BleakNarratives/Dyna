package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.bus.PetRockFace
import com.example.core.bus.PetRockMode
import com.example.core.bus.PetRockMood
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.PhosphorMint
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TelemetryCobalt

/**
 * Interactive "Pet Rock 2027" procedural Compose Canvas mascot ("Sharpie + Whiteout Rock").
 *
 * Interactive behaviors:
 * - **Tap (Poke)**: Cycles behavioral mode (`SHERPA`, `ANGRY_REVIEWER`, `DOCTOR`, `ONBOARD`)
 *   and runs that mode's live diagnostic immediately.
 * - **Long-Press (or rapid frustrated taps)**: Squishes the rock and triggers the
 *   synthesized Digital Whoopie Cushion easter egg to vent operator tension.
 * - **Dynamic Faces**:
 *   - [PetRockFace.DROOPY_POOPY_PANTS]: Draggy/droopy eyelids & slumped frown when frustrated.
 *   - [PetRockFace.TIRED_UNKEMPT]: Unkempt spiky hair tufts & heavy half-lidded eyes when tired.
 *   - [PetRockFace.SMILEY_LOCKED_IN]: Raised cheekbones, tight chin & crisp smile when clicking.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PetRockCanvas(
    mood: PetRockMood,
    mode: PetRockMode,
    face: PetRockFace,
    tapCount: Int,
    squishPulse: Int,
    onTap: () -> Unit,
    onLongPressWhoopie: () -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 120.dp,
    frustrationThrottled: Boolean = false
) {
    val breathe = if (frustrationThrottled) {
        1.0f
    } else {
        val transition = rememberInfiniteTransition(label = "pet_rock_pulse")
        val animatedBreathe by transition.animateFloat(
            initialValue = 0.975f,
            targetValue = 1.025f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe"
        )
        animatedBreathe
    }

    val boopScale by animateFloatAsState(
        targetValue = if (tapCount % 2 == 1) 1.045f else 1.0f,
        animationSpec = if (frustrationThrottled) {
            tween(durationMillis = 90)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 250f)
        },
        label = "boop_scale"
    )

    val squishX by animateFloatAsState(
        targetValue = if (squishPulse % 2 == 1) 1.12f else 1.0f,
        animationSpec = if (frustrationThrottled) {
            tween(durationMillis = 90)
        } else {
            spring(dampingRatio = 0.62f, stiffness = 280f)
        },
        label = "squish_x"
    )
    val squishY by animateFloatAsState(
        targetValue = if (squishPulse % 2 == 1) 0.88f else 1.0f,
        animationSpec = if (frustrationThrottled) {
            tween(durationMillis = 90)
        } else {
            spring(dampingRatio = 0.62f, stiffness = 280f)
        },
        label = "squish_y"
    )

    val accentColor by animateColorAsState(
        targetValue = when {
            mode == PetRockMode.ANGRY_REVIEWER -> AlertCoral
            mood == PetRockMood.CALM -> PhosphorMint
            mood == PetRockMood.THINKING -> TelemetryCobalt
            mood == PetRockMood.SYNCING -> PhosphorMint
            mood == PetRockMood.SQUAWKING -> SignalAmber
            mood == PetRockMood.ALERT -> AlertCoral
            mood == PetRockMood.ROLLBACK -> SignalAmber
            else -> PhosphorMint
        },
        animationSpec = tween(240),
        label = "mood_accent"
    )

    val rockFillTop = MaterialTheme.colorScheme.surfaceVariant
    val rockFillBottom = MaterialTheme.colorScheme.surface
    val rockOutline = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .testTag("pet_rock_canvas")
            .semantics {
                contentDescription = "Pet Rock 2027 in ${mode.label} mode, face $face. Tap to poke mode, hold for whoopie cushion."
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onTap,
                onLongClick = onLongPressWhoopie
            )
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val rx = (minOf(w, h) * 0.45f) * breathe * boopScale * squishX
        val ry = (minOf(w, h) * 0.45f) * breathe * boopScale * squishY

        // Outer telemetry aura ring
        drawCircle(
            color = accentColor.copy(alpha = 0.22f),
            radius = maxOf(rx, ry) * 1.08f,
            center = Offset(cx, cy),
            style = Stroke(width = 3.dp.toPx())
        )

        // Asymmetric faceted obsidian monolith silhouette
        val rockPath = Path().apply {
            moveTo(cx - rx * 0.62f, cy - ry * 0.70f)
            lineTo(cx + rx * 0.18f, cy - ry * 0.84f)
            lineTo(cx + rx * 0.84f, cy - ry * 0.34f)
            lineTo(cx + rx * 0.76f, cy + ry * 0.60f)
            lineTo(cx + rx * 0.05f, cy + ry * 0.82f)
            lineTo(cx - rx * 0.78f, cy + ry * 0.56f)
            lineTo(cx - rx * 0.86f, cy - ry * 0.12f)
            close()
        }

        drawPath(
            path = rockPath,
            brush = Brush.verticalGradient(colors = listOf(rockFillTop, rockFillBottom))
        )
        drawPath(
            path = rockPath,
            color = rockOutline,
            style = Stroke(width = 2.dp.toPx())
        )

        // Unkempt spiky Sharpie hair tufts when TIRED_UNKEMPT
        if (face == PetRockFace.TIRED_UNKEMPT) {
            val hairPath = Path().apply {
                moveTo(cx - rx * 0.35f, cy - ry * 0.74f)
                lineTo(cx - rx * 0.44f, cy - ry * 1.02f)
                lineTo(cx - rx * 0.14f, cy - ry * 0.80f)
                lineTo(cx - rx * 0.02f, cy - ry * 1.08f)
                lineTo(cx + rx * 0.14f, cy - ry * 0.82f)
                lineTo(cx + rx * 0.36f, cy - ry * 0.98f)
                lineTo(cx + rx * 0.28f, cy - ry * 0.72f)
            }
            drawPath(
                path = hairPath,
                color = accentColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Mode indicator brow / reticle
        if (mode == PetRockMode.ANGRY_REVIEWER) {
            // Furrowed angry reviewer V-brows
            drawLine(
                color = AlertCoral,
                start = Offset(cx - rx * 0.45f, cy - ry * 0.34f),
                end = Offset(cx - rx * 0.14f, cy - ry * 0.20f),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = AlertCoral,
                start = Offset(cx + rx * 0.45f, cy - ry * 0.34f),
                end = Offset(cx + rx * 0.14f, cy - ry * 0.20f),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        } else if (mode == PetRockMode.DOCTOR) {
            // Minimalist medical/diagnostic cross on brow
            val crossCx = cx
            val crossCy = cy - ry * 0.52f
            drawLine(
                color = accentColor,
                start = Offset(crossCx - 5.dp.toPx(), crossCy),
                end = Offset(crossCx + 5.dp.toPx(), crossCy),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = accentColor,
                start = Offset(crossCx, crossCy - 5.dp.toPx()),
                end = Offset(crossCx, crossCy + 5.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
        }

        // Expressive Eyes (adapts to face: Droopy vs Tired half-lids vs Smiley raised vs Calm)
        val eyeY = when (face) {
            PetRockFace.DROOPY_POOPY_PANTS -> cy + ry * 0.02f
            PetRockFace.SMILEY_LOCKED_IN -> cy - ry * 0.12f
            else -> cy - ry * 0.06f
        }
        val eyeOffsetX = rx * 0.28f
        val eyeW = rx * 0.20f
        val eyeH = when (face) {
            PetRockFace.TIRED_UNKEMPT -> ry * 0.10f
            PetRockFace.DROOPY_POOPY_PANTS -> ry * 0.15f
            PetRockFace.SMILEY_LOCKED_IN -> ry * 0.24f
            PetRockFace.POKER_CALM -> ry * 0.22f
        }

        drawRoundRect(
            color = accentColor,
            topLeft = Offset(cx - eyeOffsetX - eyeW / 2f, eyeY - eyeH / 2f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(cx + eyeOffsetX - eyeW / 2f, eyeY - eyeH / 2f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Facial expression mouth & cheekbones/chin details
        when (face) {
            PetRockFace.SMILEY_LOCKED_IN -> {
                // Raised cheekbones + crisp upward smile + tight chin line
                drawLine(
                    color = accentColor.copy(alpha = 0.7f),
                    start = Offset(cx - rx * 0.44f, cy + ry * 0.08f),
                    end = Offset(cx - rx * 0.26f, cy + ry * 0.02f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accentColor.copy(alpha = 0.7f),
                    start = Offset(cx + rx * 0.44f, cy + ry * 0.08f),
                    end = Offset(cx + rx * 0.26f, cy + ry * 0.02f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val smile = Path().apply {
                    moveTo(cx - rx * 0.26f, cy + ry * 0.24f)
                    quadraticTo(cx, cy + ry * 0.44f, cx + rx * 0.26f, cy + ry * 0.24f)
                }
                drawPath(smile, color = accentColor, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                // Tight chin dimple bar
                drawLine(
                    color = accentColor.copy(alpha = 0.55f),
                    start = Offset(cx - rx * 0.12f, cy + ry * 0.54f),
                    end = Offset(cx + rx * 0.12f, cy + ry * 0.54f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            PetRockFace.DROOPY_POOPY_PANTS -> {
                // Draggy downward frown + droopy cheek lines
                val frown = Path().apply {
                    moveTo(cx - rx * 0.28f, cy + ry * 0.40f)
                    quadraticTo(cx, cy + ry * 0.20f, cx + rx * 0.28f, cy + ry * 0.40f)
                }
                drawPath(frown, color = accentColor, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
            }
            PetRockFace.TIRED_UNKEMPT -> {
                // Flat weary mouth wave
                val flat = Path().apply {
                    moveTo(cx - rx * 0.22f, cy + ry * 0.30f)
                    quadraticTo(cx - rx * 0.06f, cy + ry * 0.36f, cx + rx * 0.22f, cy + ry * 0.28f)
                }
                drawPath(flat, color = accentColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            }
            PetRockFace.POKER_CALM -> {
                val mouthW = if (mood == PetRockMood.SQUAWKING) rx * 0.38f else rx * 0.28f
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.85f),
                    topLeft = Offset(cx - mouthW / 2f, cy + ry * 0.28f),
                    size = Size(mouthW, 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}
