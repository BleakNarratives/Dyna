package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.settings.AnimationTier
import com.example.ui.theme.AcidLime
import com.example.ui.theme.JobsiteYellow
import com.example.ui.theme.SignalRed
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Computes real **Swarm Health (0..100)** and **Cadence BPM (64..148)** from live repository
 * telemetry so no metric on the terminal pulse bar is ever faked or static.
 */
data class SwarmPulseTelemetry(
    val bpm: Int,
    val healthPercent: Int,
    val healthLabel: String
)

fun computeSwarmPulseTelemetry(
    onlineNodes: Int,
    totalNodes: Int,
    pendingRcloneDeltas: Int,
    recentEventCount: Int,
    helperApproved: Boolean,
    isOnline: Boolean
): SwarmPulseTelemetry {
    val nodeRatio = if (totalNodes > 0) onlineNodes.toFloat() / totalNodes.toFloat() else 0.5f
    var health = (62f + nodeRatio * 36f).roundToInt()
    if (!helperApproved) health -= 28
    if (pendingRcloneDeltas > 0) health -= (pendingRcloneDeltas * 3).coerceAtMost(18)
    if (!isOnline) health -= 8
    val clampedHealth = health.coerceIn(18, 100)

    val bpm = (64 + (recentEventCount * 1.1f).roundToInt() + pendingRcloneDeltas * 4 +
        (if (!helperApproved) 26 else 0) + (if (isOnline) 6 else 0)).coerceIn(64, 148)

    val label = when {
        !helperApproved || clampedHealth < 60 -> "ALERT"
        pendingRcloneDeltas > 0 || !isOnline -> "QUEUED"
        else -> "NOMINAL"
    }
    return SwarmPulseTelemetry(bpm = bpm, healthPercent = clampedHealth, healthLabel = label)
}

/**
 * Dual-Channel **Terminal Cursor Proximity Heartbeat & Swarm Health Strip**.
 *
 * Interaction Mechanics:
 * - Features a live blinking terminal cursor block (`▌`) at the left reticle.
 * - When the user **presses and holds** on the touchscreen and drags/brings their finger
 *   closer to the blinking terminal cursor (or triggers the hardware proximity sensor),
 *   `cursorProximity` rises smoothly from `0.0` (far) -> `1.0` (locked onto cursor):
 *   - **Channel 1 (BPM Heartbeat)**: Cursor transitions from idle blink into a dual-peak
 *     *lub-dub* cardiac pulse driven by [telemetry.bpm].
 *   - **Channel 2 (Swarm Health Chromatic Channel)**: Shifts waveform color & pulse envelope
 *     across Acid Lime (Nominal), High-Vis Yellow (Offline/Queued), and Signal Red (Alert/Blocked).
 */
@Composable
fun TerminalCursorPulseBar(
    telemetry: SwarmPulseTelemetry,
    isHardwareNear: Boolean,
    animationTier: AnimationTier,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize(400, 72)) }
    var fingerHeld by remember { mutableStateOf(false) }
    var pointerProximity by remember { mutableFloatStateOf(0f) }

    val effectiveProximity = when {
        fingerHeld -> pointerProximity
        isHardwareNear -> 0.88f
        else -> 0.14f
    }

    // Channel 2 chromatic swarm health mapping (Lime Green / Yellow / Red)
    val healthColor = when {
        telemetry.healthPercent >= 80 -> AcidLime
        telemetry.healthPercent >= 60 -> JobsiteYellow
        else -> SignalRed
    }
    val bpmColor = if (effectiveProximity > 0.55f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary

    val transition = rememberInfiniteTransition(label = "terminal_cursor_heartbeat")
    val beatMs = (60_000f / telemetry.bpm.coerceAtLeast(45)).roundToInt().coerceIn(380, 1200)
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = beatMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lub_dub_phase"
    )

    // Cardiac lub-dub envelope: two sharp peaks per beat cycle when finger locks in near cursor
    val lub = exp(-((phase - 0.18f) * (phase - 0.18f)) / 0.0025f)
    val dub = 0.62f * exp(-((phase - 0.34f) * (phase - 0.34f)) / 0.0032f)
    val cardiacAmplitude = if (animationTier == AnimationTier.OFF) 0.3f else (lub + dub).coerceIn(0f, 1.2f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("terminal_cursor_pulse_bar")
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fingerHeld = true
                    val cursorTarget = Offset(34f, boxSize.height / 2f)
                    val maxDist = (boxSize.width.toFloat() * 0.8f).coerceAtLeast(160f)
                    fun updateProx(pos: Offset) {
                        val d = hypot(pos.x - cursorTarget.x, pos.y - cursorTarget.y)
                        pointerProximity = (1f - (d / maxDist)).coerceIn(0f, 1f)
                    }
                    updateProx(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        updateProx(change.position)
                    }
                    fingerHeld = false
                    pointerProximity = 0f
                }
            },
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (effectiveProximity > 0.65f) 1.5.dp else 1.dp,
            color = healthColor.copy(alpha = 0.35f + 0.55f * effectiveProximity)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (fingerHeld || isHardwareNear) {
                        "PROX LOCK ${(effectiveProximity * 100).roundToInt()}% • CH1 ${telemetry.bpm} BPM"
                    } else {
                        "HOLD & SLIDE TO CURSOR ▌ FOR BPM + SWARM PULSE"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = bpmColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "CH2 SWARM ${telemetry.healthPercent}% [${telemetry.healthLabel}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = healthColor,
                    fontWeight = FontWeight.Bold
                )
            }

            // Live Terminal Cursor + ECG Cardiac + Swarm Health Waveform Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                val h = size.height
                val w = size.width
                val midY = h / 2f
                val cursorX = 14.dp.toPx()

                // Proximity ripple rings radiating from the terminal cursor as finger nears it
                if (effectiveProximity > 0.3f && animationTier != AnimationTier.OFF) {
                    val rippleR = (8.dp.toPx() + 14.dp.toPx() * effectiveProximity * (0.4f + 0.6f * cardiacAmplitude))
                    drawCircle(
                        color = healthColor.copy(alpha = 0.25f * effectiveProximity),
                        radius = rippleR,
                        center = Offset(cursorX, midY),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }

                // Blinking / Heartbeat Terminal Block Cursor ▌
                val cursorAlpha = if (fingerHeld || isHardwareNear) {
                    (0.35f + 0.65f * cardiacAmplitude).coerceIn(0f, 1f)
                } else {
                    if (phase < 0.55f) 0.92f else 0.18f
                }
                val cursorHeight = h * (0.66f + 0.24f * effectiveProximity * cardiacAmplitude)
                drawRect(
                    color = healthColor.copy(alpha = cursorAlpha),
                    topLeft = Offset(cursorX - 4.dp.toPx(), midY - cursorHeight / 2f),
                    size = androidx.compose.ui.geometry.Size(8.dp.toPx(), cursorHeight)
                )

                // Dual-channel ECG wave across remaining width
                val waveStartX = cursorX + 16.dp.toPx()
                val span = (w - waveStartX).coerceAtLeast(40f)
                val stepCount = if (animationTier == AnimationTier.LOW_RESOURCE) 18 else 40
                val ampPx = h * (0.14f + 0.32f * effectiveProximity)

                val path = Path()
                for (i in 0..stepCount) {
                    val t = i.toFloat() / stepCount.toFloat()
                    val x = waveStartX + t * span
                    // Travel a crisp ECG pulse packet across [0..1] synced with cardiac phase
                    val localPhase = (t - phase + 1f) % 1f
                    val ecgSpike = exp(-((localPhase - 0.18f) * (localPhase - 0.18f)) / 0.0016f) -
                        0.45f * exp(-((localPhase - 0.25f) * (localPhase - 0.25f)) / 0.0012f) +
                        0.38f * exp(-((localPhase - 0.36f) * (localPhase - 0.36f)) / 0.0028f)
                    val y = midY - ecgSpike * ampPx
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                drawPath(
                    path = path,
                    color = healthColor.copy(alpha = 0.45f + 0.5f * effectiveProximity),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}
