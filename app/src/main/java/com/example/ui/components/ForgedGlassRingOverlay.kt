package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.settings.AnimationTier
import com.example.core.settings.DynaPalettePreset
import com.example.core.settings.DynaVisualSettings
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * **The Forged Glass Ring (`ForgedGlassRingOverlay`)** — ModMind floating radial orb menu.
 *
 * Key Mechanics:
 * 1. **Last-Known Coordinate Memory**: Can be dragged anywhere over the UI and dismissed;
 *    re-opening via hands-free Whistle / Clap / Finger-Snap OR the summon pill restores it
 *    at the exact `(ringLastXFraction, ringLastYFraction)` position saved prior to dismissal.
 * 2. **Human-Hand -> AI-Refined Morph Animation**:
 *    - When untouched (`approachProximity -> 0f`), renders warm hand-sketched imperfect concentric
 *      carpenter's strokes, wobble ticks, and asymmetric human chalk marks.
 *    - As the user's pointer moves/hovers closer (`approachProximity -> 1f`) OR hardware proximity
 *      triggers OR the radial ring opens, AI refinement springs in: jagged hand arcs lock cleanly
 *      into beveled forged-glass arcs, crisp degree ticks, and specular refraction gradients.
 * 3. **6 Radial Quick-Action Petals + Inline Theme/Poof Tuner**:
 *    - Instant access to Sync, Sherpa, NAT Snapshot, Squawk, Whoopie/Acoustic Test, and Theme/Poof Tuning.
 */
@Composable
fun ForgedGlassRingOverlay(
    visualSettings: DynaVisualSettings,
    isRingExpanded: Boolean,
    isRingVisible: Boolean,
    isHardwareNear: Boolean,
    pointerOffset: Offset?,
    onToggleExpanded: (Boolean) -> Unit,
    onDismissRing: () -> Unit,
    onSummonRing: () -> Unit,
    onSaveRingPosition: (Float, Float) -> Unit,
    onQuickSync: () -> Unit,
    onQuickSherpa: () -> Unit,
    onQuickNatSnapshot: () -> Unit,
    onQuickSquawk: () -> Unit,
    onSimulateClapOrWhoopie: () -> Unit,
    onSelectPalette: (DynaPalettePreset) -> Unit,
    onSelectAnimationTier: (AnimationTier) -> Unit,
    onChangePoofSpeed: (Float) -> Unit,
    onToggleHandsFreeArmed: (Boolean) -> Unit,
    onToggleAutoCalmOnFrustration: (Boolean) -> Unit = {},
    onStopAllAudio: () -> Unit = {},
    onOpenOptions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showTunerSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxW = with(density) { maxWidth.toPx() }.coerceAtLeast(320f)
        val maxH = with(density) { maxHeight.toPx() }.coerceAtLeast(480f)
        val orbSizeDp = if (isRingExpanded) 172.dp else 66.dp
        val orbSizePx = with(density) { orbSizeDp.toPx() }
        val topClearPx = with(density) { 32.dp.toPx() }
        val bottomClearPx = with(density) { 96.dp.toPx() }

        val centerPxX = (maxW * visualSettings.ringLastXFraction).coerceIn(orbSizePx / 2f, maxW - orbSizePx / 2f)
        val centerPxY = (maxH * visualSettings.ringLastYFraction).coerceIn(
            orbSizePx / 2f + topClearPx,
            (maxH - orbSizePx / 2f - bottomClearPx).coerceAtLeast(orbSizePx / 2f + topClearPx)
        )

        val pointerNearRing = if (pointerOffset != null) {
            val dist = hypot(pointerOffset.x - centerPxX, pointerOffset.y - centerPxY)
            (1f - (dist / 200f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val targetRefinement = when {
            isRingExpanded -> 1f
            isHardwareNear -> 0.92f
            else -> pointerNearRing
        }
        val aiRefinement by animateFloatAsState(
            targetValue = targetRefinement,
            animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
            label = "hand_to_ai_morph"
        )

        // When ring is dismissed, show a tiny quiet recall chip at top-end or hands-free badge
        if (!isRingVisible) {
            Surface(
                onClick = onSummonRing,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
                    .testTag("summon_forged_ring_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = "Summon Forged Glass Ring at last position",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (visualSettings.handsFreeRingArmed) "RING ARMED" else "RING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isRingVisible,
            enter = scaleIn(spring(dampingRatio = 0.72f, stiffness = 260f)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.offset {
                IntOffset(
                    x = (centerPxX - orbSizePx / 2f).roundToInt(),
                    y = (centerPxY - orbSizePx / 2f).roundToInt()
                )
            }
        ) {
            var dragX by remember(visualSettings.ringLastXFraction) { mutableFloatStateOf(centerPxX) }
            var dragY by remember(visualSettings.ringLastYFraction) { mutableFloatStateOf(centerPxY) }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(orbSizeDp)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                onSaveRingPosition(dragX / maxW, dragY / maxH)
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount.x).coerceIn(orbSizePx / 2f, maxW - orbSizePx / 2f)
                            dragY = (dragY + dragAmount.y).coerceIn(orbSizePx / 2f, maxH - orbSizePx / 2f)
                            onSaveRingPosition(dragX / maxW, dragY / maxH)
                        }
                    }
            ) {
                val primary = MaterialTheme.colorScheme.primary
                val secondary = MaterialTheme.colorScheme.secondary
                val tertiary = MaterialTheme.colorScheme.tertiary
                val surface = MaterialTheme.colorScheme.surface

                // Hand-Sketched -> AI-Refined Forged Glass Ring Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("forged_glass_ring_canvas")
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = (minOf(size.width, size.height) * 0.46f)

                    // 1. Frosted obsidian glass core body (fades sharper as AI refinement -> 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                surface.copy(alpha = 0.92f),
                                primary.copy(alpha = 0.14f + 0.18f * aiRefinement),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = outerR * 1.06f
                        ),
                        radius = outerR
                    )

                    // 2. Human-hand imperfect sketch strokes (fade OUT as AI refinement -> 1f)
                    val handAlpha = (1f - aiRefinement).coerceIn(0f, 1f)
                    if (handAlpha > 0.04f) {
                        val wobble = 2.6.dp.toPx() * handAlpha
                        val handRing = Path().apply {
                            val steps = 20
                            for (i in 0..steps) {
                                val angle = (2.0 * PI * i) / steps
                                val jitter = wobble * sin(i * 2.3f) * cos(i * 1.7f)
                                val r = outerR * 0.88f + jitter
                                val px = cx + r * cos(angle).toFloat()
                                val py = cy + r * sin(angle).toFloat()
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }
                        drawPath(
                            path = handRing,
                            color = secondary.copy(alpha = 0.78f * handAlpha),
                            style = Stroke(
                                width = 2.0.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 7f)),
                                cap = StrokeCap.Round
                            )
                        )
                    }

                    // 3. AI-refined Forged Glass precision arcs & cardinal ticks (fade IN as aiRefinement -> 1f)
                    if (aiRefinement > 0.08f) {
                        val glassAlpha = aiRefinement
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.9f * glassAlpha),
                                    secondary.copy(alpha = 0.85f * glassAlpha),
                                    tertiary.copy(alpha = 0.85f * glassAlpha),
                                    primary.copy(alpha = 0.9f * glassAlpha)
                                ),
                                center = Offset(cx, cy)
                            ),
                            radius = outerR * 0.92f,
                            style = Stroke(width = (2.4f + 1.4f * glassAlpha).dp.toPx())
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.25f * glassAlpha),
                            radius = outerR * 0.70f,
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Precision laser ticks around ring perimeter
                        for (deg in 0 until 360 step 30) {
                            val rad = Math.toRadians(deg.toDouble())
                            val inner = outerR * 0.78f
                            val outer = outerR * 0.88f
                            drawLine(
                                color = primary.copy(alpha = 0.7f * glassAlpha),
                                start = Offset(cx + inner * cos(rad).toFloat(), cy + inner * sin(rad).toFloat()),
                                end = Offset(cx + outer * cos(rad).toFloat(), cy + outer * sin(rad).toFloat()),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Center orb button (toggles radial petals open / closed)
                SmallFloatingActionButton(
                    onClick = { onToggleExpanded(!isRingExpanded) },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("forged_ring_center_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = if (isRingExpanded) "Collapse Forged Ring" else "Open Forged Glass Ring"
                    )
                }

                // 6 Radial Petals around the Forged Ring when expanded
                if (isRingExpanded) {
                    val radialRadius = 60.dp
                    val petals = listOf(
                        Triple(Icons.Rounded.Sync, "Sync All", onQuickSync),
                        Triple(Icons.Rounded.FolderOpen, "Sherpa", onQuickSherpa),
                        Triple(Icons.Rounded.History, "NAT", onQuickNatSnapshot),
                        Triple(Icons.Rounded.CellTower, "Squawk", onQuickSquawk),
                        Triple(Icons.Rounded.Palette, "Theme & Speed") { showTunerSheet = !showTunerSheet },
                        Triple(Icons.Rounded.Close, "Dismiss Ring") {
                            showTunerSheet = false
                            onToggleExpanded(false)
                            onDismissRing()
                        }
                    )
                    petals.forEachIndexed { idx, (icon, desc, action) ->
                        val angle = Math.toRadians((idx * 60 - 90).toDouble())
                        val dx = (cos(angle) * radialRadius.value).dp
                        val dy = (sin(angle) * radialRadius.value).dp
                        Surface(
                            onClick = {
                                action()
                                if (desc != "Theme & Speed" && desc != "Dismiss Ring") {
                                    onToggleExpanded(false)
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .offset(x = dx, y = dy)
                                .size(40.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ring_petal_${desc.lowercase().replace(" ", "_")}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = desc,
                                    tint = if (desc == "Dismiss Ring") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Inline Palette (Red / Yellow / Lime / Brown), Poof Speed & Hands-Free Ring Tuner
        AnimatedVisibility(
            visible = showTunerSheet && isRingVisible,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("visual_tuner_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FORGED RING • THEME & POOF TUNER",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showTunerSheet = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close visual tuner")
                        }
                    }

                    Text("Field Color Palette", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DynaPalettePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = visualSettings.palettePreset == preset,
                                onClick = { onSelectPalette(preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("palette_chip_${preset.name}")
                            )
                        }
                    }

                    Text("Poof Animation Performance Tier", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimationTier.entries.forEach { tier ->
                            FilterChip(
                                selected = visualSettings.animationTier == tier,
                                onClick = { onSelectAnimationTier(tier) },
                                label = { Text(tier.label) },
                                modifier = Modifier.testTag("anim_tier_${tier.name}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scroll Poof Speed (${String.format(Locale.US, "%.1fx", visualSettings.poofSpeedMultiplier)})",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Slider(
                        value = visualSettings.poofSpeedMultiplier.coerceIn(0.35f, 2.0f),
                        onValueChange = onChangePoofSpeed,
                        valueRange = 0.35f..2.0f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Calm on Frustration", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "Dials back animations on fast thrash or stress",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = visualSettings.autoCalmOnFrustration,
                            onCheckedChange = onToggleAutoCalmOnFrustration,
                            modifier = Modifier.testTag("ring_auto_calm_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Hearing, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text("Hands-Free Clap/Whistle/Snap Ring", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "Summons Forged Ring back at last spot",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = visualSettings.handsFreeRingArmed,
                            onCheckedChange = onToggleHandsFreeArmed,
                            modifier = Modifier.testTag("ring_hands_free_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onSimulateClapOrWhoopie,
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Test Ring",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                showTunerSheet = false
                                onOpenOptions()
                            },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.testTag("ring_open_options_button")
                        ) {
                            Text(
                                text = "Options",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Surface(
                            onClick = onStopAllAudio,
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.testTag("ring_stop_audio_button")
                        ) {
                            Text(
                                text = "Mute",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
