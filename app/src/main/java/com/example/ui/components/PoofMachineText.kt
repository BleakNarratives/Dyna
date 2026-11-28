package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.settings.AnimationTier
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest

/**
 * Shared composition-local configuration driving Stripe-Dev-style "Poof Machine"
 * scroll-reactive typography across all screens without extra viewmodel overhead.
 */
data class PoofMachineConfig(
    val animationTier: AnimationTier = AnimationTier.FULL_POOF,
    val speedMultiplier: Float = 0.78f,
    val scrollVelocityFactor: Float = 1.0f,
    val frustrationThrottled: Boolean = false
)

val LocalPoofConfig = compositionLocalOf { PoofMachineConfig() }

/**
 * Tracks a [LazyListState]'s instantaneous scroll velocity and thrashing reversals,
 * publishing a normalized speed multiplier + frustration dial-back into [LocalPoofConfig].
 */
@Composable
fun ProvideScrollPoofEnvironment(
    listState: LazyListState,
    animationTier: AnimationTier,
    speedMultiplier: Float,
    userFrustrated: Boolean = false,
    autoCalmOnFrustration: Boolean = true,
    content: @Composable () -> Unit
) {
    var velocityFactor by remember { mutableFloatStateOf(1.0f) }
    var thrashThrottled by remember { mutableStateOf(false) }

    LaunchedEffect(listState, animationTier, autoCalmOnFrustration) {
        if (animationTier == AnimationTier.OFF) {
            velocityFactor = 1.0f
            thrashThrottled = false
            return@LaunchedEffect
        }
        var prevOffset = listState.firstVisibleItemScrollOffset
        var prevIndex = listState.firstVisibleItemIndex
        var prevTime = System.currentTimeMillis()
        var prevDir = 0
        var rapidReversals = 0
        var lastFastTime = 0L

        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { (idx, off) ->
                val now = System.currentTimeMillis()
                val dt = (now - prevTime).coerceAtLeast(16L)
                val signedDelta = (idx - prevIndex) * 180 + (off - prevOffset)
                val deltaPx = abs(signedDelta)
                val dir = when {
                    signedDelta > 6 -> 1
                    signedDelta < -6 -> -1
                    else -> prevDir
                }
                val pxPerSec = (deltaPx * 1000f) / dt.toFloat()

                if (autoCalmOnFrustration && pxPerSec > 2600f) {
                    lastFastTime = now
                    if (prevDir != 0 && dir != prevDir) {
                        rapidReversals++
                    }
                    if (pxPerSec > 3400f || rapidReversals >= 2) {
                        thrashThrottled = true
                    }
                } else if (now - lastFastTime > 1200L) {
                    rapidReversals = 0
                    thrashThrottled = false
                }

                // Map drag speed -> 1.0x..2.2x smoothly without frantic jumping
                velocityFactor = (1.0f + (pxPerSec / 2400f)).coerceIn(1.0f, 2.2f)
                prevIndex = idx
                prevOffset = off
                prevDir = dir
                prevTime = now
            }
    }

    val effectiveThrottled = autoCalmOnFrustration && (userFrustrated || thrashThrottled)

    CompositionLocalProvider(
        LocalPoofConfig provides PoofMachineConfig(
            animationTier = animationTier,
            speedMultiplier = speedMultiplier,
            scrollVelocityFactor = velocityFactor,
            frustrationThrottled = effectiveThrottled
        ),
        content = content
    )
}

/**
 * Stripe-Dev / "Poof Machine" left-to-right kinetic reveal Text.
 *
 * Behavior:
 * - Calm deliberate left-to-right reveal at default `0.78x` speed.
 * - Automatically dials back to crisp, ultra-efficient ~85ms chunk snaps with zero cursor
 *   shimmer whenever `frustrationThrottled` is active so screen drags stay effortless.
 */
@Composable
fun PoofMachineText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    fontWeight: FontWeight? = null,
    triggerKey: Any? = text
) {
    val config = LocalPoofConfig.current
    val resolvedColor = if (color != Color.Unspecified) color else style.color.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface
    val accentGlow = MaterialTheme.colorScheme.primary

    if (config.animationTier == AnimationTier.OFF || text.isEmpty()) {
        Text(
            text = text,
            modifier = modifier,
            style = style,
            color = resolvedColor,
            maxLines = maxLines,
            fontWeight = fontWeight
        )
        return
    }

    val effectiveTier = if (config.frustrationThrottled) {
        AnimationTier.LOW_RESOURCE
    } else {
        config.animationTier
    }

    val density = LocalDensity.current
    val viewportHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }.coerceAtLeast(480f)
    var proximityToFocal by remember { mutableFloatStateOf(0.85f) }
    var hasEnteredViewport by remember(triggerKey) { mutableStateOf(false) }
    val progress = remember(triggerKey) { Animatable(if (effectiveTier == AnimationTier.LOW_RESOURCE) 0.45f else 0f) }

    LaunchedEffect(hasEnteredViewport, triggerKey, effectiveTier, config.speedMultiplier, config.frustrationThrottled) {
        if (!hasEnteredViewport) return@LaunchedEffect
        val baseDuration = when (effectiveTier) {
            AnimationTier.FULL_POOF -> (280 + (text.length * 5).coerceAtMost(340))
            AnimationTier.LOW_RESOURCE -> 85
            AnimationTier.OFF -> 0
        }
        val effectiveFactor = if (config.frustrationThrottled) {
            1.4f
        } else {
            (config.speedMultiplier * config.scrollVelocityFactor * (0.75f + 0.45f * proximityToFocal))
                .coerceIn(0.35f, 3.8f)
        }
        val durationMs = (baseDuration / effectiveFactor).roundToInt().coerceIn(55, 760)

        progress.snapTo(if (config.frustrationThrottled) 0.5f else 0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    val annotated = remember(text, p, resolvedColor, accentGlow, effectiveTier) {
        if (p >= 0.995f) {
            null
        } else {
            val total = text.length
            val rawVisible = (total * p).roundToInt().coerceIn(0, total)
            val visibleCount = if (effectiveTier == AnimationTier.LOW_RESOURCE) {
                ((p * 4f).roundToInt() / 4f * total).roundToInt().coerceIn(1, total)
            } else {
                rawVisible
            }
            val frontierSpan = if (effectiveTier == AnimationTier.FULL_POOF) 2 else 0
            val settledEnd = (visibleCount - frontierSpan).coerceAtLeast(0)

            buildAnnotatedString {
                if (settledEnd > 0) {
                    withStyle(SpanStyle(color = resolvedColor)) {
                        append(text.substring(0, settledEnd))
                    }
                }
                if (visibleCount > settledEnd) {
                    withStyle(SpanStyle(color = accentGlow, fontWeight = FontWeight.Bold)) {
                        append(text.substring(settledEnd, visibleCount))
                    }
                }
                if (visibleCount < total) {
                    if (config.animationTier == AnimationTier.FULL_POOF) {
                        withStyle(SpanStyle(color = accentGlow.copy(alpha = 0.85f), fontWeight = FontWeight.Bold)) {
                            append("▌")
                        }
                        if (visibleCount + 1 < total) {
                            withStyle(SpanStyle(color = resolvedColor.copy(alpha = 0.14f))) {
                                append(text.substring(visibleCount + 1))
                            }
                        }
                    } else {
                        withStyle(SpanStyle(color = resolvedColor.copy(alpha = 0.18f))) {
                            append(text.substring(visibleCount))
                        }
                    }
                }
            }
        }
    }

    val trackingModifier = modifier.onGloballyPositioned { coords ->
        val y = coords.positionInWindow().y
        val center = viewportHeightPx * 0.48f
        val distNorm = (abs(y - center) / (viewportHeightPx * 0.7f)).coerceIn(0f, 1f)
        proximityToFocal = 1f - distNorm
        if (y in -120f..(viewportHeightPx * 1.1f)) {
            hasEnteredViewport = true
        }
    }

    if (annotated == null) {
        Text(
            text = text,
            modifier = trackingModifier,
            style = style,
            color = resolvedColor,
            maxLines = maxLines,
            fontWeight = fontWeight
        )
    } else {
        Text(
            text = annotated,
            modifier = trackingModifier,
            style = style,
            maxLines = maxLines,
            fontWeight = fontWeight
        )
    }
}
