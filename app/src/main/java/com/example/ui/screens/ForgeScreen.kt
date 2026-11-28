package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.settings.AnimationTier
import com.example.core.settings.BacksplashMode
import com.example.core.settings.DynaPalettePreset
import com.example.data.local.SkillEntity
import com.example.ui.PetRockUiState
import com.example.ui.components.BlockActionDialog
import com.example.ui.components.BlockActionTarget
import com.example.ui.components.PoofMachineText
import com.example.ui.components.ProvideScrollPoofEnvironment
import java.util.Locale

/**
 * Forge Console: Custom Modular Skills (`SKILL.md` Builder), Automated Testing & CI/CD
 * Pipeline Orchestrator, and Android OS Surface Integrations.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ForgeScreen(
    state: PetRockUiState,
    onCreateSkill: (String, String, String, String) -> Unit,
    onToggleSkill: (SkillEntity) -> Unit,
    onRunCiSuite: () -> Unit,
    onCopyCiYaml: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onRefreshOsTelemetry: () -> Unit,
    onIngestClipboard: () -> Unit,
    onSelectPalette: (DynaPalettePreset) -> Unit,
    onSelectBacksplashMode: (BacksplashMode) -> Unit,
    onPickCustomBacksplash: () -> Unit,
    onOpenOptions: () -> Unit,
    onSelectAnimationTier: (AnimationTier) -> Unit,
    onChangePoofSpeed: (Float) -> Unit,
    onToggleAutoCalmOnFrustration: (Boolean) -> Unit,
    onToggleHandsFreeArmed: (Boolean) -> Unit,
    onSummonRing: () -> Unit,
    onStopAllAudio: () -> Unit,
    onCopyBlock: (String, String) -> Unit,
    onShareBlock: (String, String) -> Unit,
    onDeleteSkill: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var skillName by remember { mutableStateOf("") }
    var skillTrigger by remember { mutableStateOf("") }
    var skillScope by remember { mutableStateOf("SWARM") }
    var skillInstructions by remember { mutableStateOf("") }
    var activeBlockMenu by remember { mutableStateOf<BlockActionTarget?>(null) }
    val listState = rememberLazyListState()

    BlockActionDialog(
        target = activeBlockMenu,
        onDismiss = { activeBlockMenu = null },
        onCopy = onCopyBlock,
        onShare = onShareBlock
    )

    ProvideScrollPoofEnvironment(
        listState = listState,
        animationTier = state.visualSettings.animationTier,
        speedMultiplier = state.visualSettings.poofSpeedMultiplier,
        userFrustrated = state.frustrationThrottled,
        autoCalmOnFrustration = state.visualSettings.autoCalmOnFrustration
    ) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("forge_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Automated Testing & Cloud Deployment CI/CD Pipeline
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "AUTOMATED CI/CD & TEST SUITE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = onCopyCiYaml) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Text(" YAML", modifier = Modifier.padding(start = 4.dp))
                                }
                                Button(
                                    onClick = onRunCiSuite,
                                    modifier = Modifier.testTag("run_ci_suite_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Text(" Run", modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }

                        state.pipelines.forEach { stage ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        PoofMachineText(
                                            text = stage.stageName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            triggerKey = stage.stageId
                                        )
                                        Text(
                                            text = stage.commandPreview,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = stage.summary,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Text(
                                        text = stage.status,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when (stage.status) {
                                            "PASS" -> MaterialTheme.colorScheme.primary
                                            "FAIL" -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.secondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Custom Modular Gemini / ModMind Skill Forge
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CUSTOM GEMINI / MODMIND SKILL FORGE",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Create modular SKILL.md packs stored in Room and indexed in TinyVectorIndex for Pet Rock routing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = skillName,
                                onValueChange = { skillName = it },
                                placeholder = { Text("Skill name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("skill_name_input")
                            )
                            OutlinedTextField(
                                value = skillTrigger,
                                onValueChange = { skillTrigger = it },
                                placeholder = { Text("Trigger phrase") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("skill_trigger_input")
                            )
                        }
                        OutlinedTextField(
                            value = skillInstructions,
                            onValueChange = { skillInstructions = it },
                            placeholder = { Text("Markdown instructions for Dyna & Helper...") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("skill_instructions_input")
                        )
                        Button(
                            onClick = {
                                onCreateSkill(skillName, skillTrigger, skillScope, skillInstructions)
                                skillName = ""
                                skillTrigger = ""
                                skillInstructions = ""
                            },
                            modifier = Modifier.testTag("create_skill_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text(" Compile & Vector-Index Skill", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }

            items(state.skills, key = { it.skillId }) { skill ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("skill_card_${skill.skillId}")
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                activeBlockMenu = BlockActionTarget(
                                    title = "${skill.name} [${skill.scope}]",
                                    shareSubject = "Dyna Skill: ${skill.name}",
                                    copyPayload = skill.instructionsMarkdown,
                                    onDelete = { onDeleteSkill(skill.skillId) }
                                )
                            }
                        ),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${skill.name} [${skill.scope}]",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Trigger: \"${skill.triggerPhrase}\" • Hold for Copy/Share/Delete",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = skill.instructionsMarkdown,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = skill.enabled,
                            onCheckedChange = { onToggleSkill(skill) }
                        )
                    }
                }
            }

            // 3. Field Palette (Red/Yellow/Lime/Brown), Poof Engine & Forged Ring Settings
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forge_visual_settings_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = "PALETTE, POOF ANIMATIONS & FORGED RING",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            OutlinedButton(onClick = onSummonRing) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                                Text(" Ring", modifier = Modifier.padding(start = 4.dp))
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
                                    selected = state.visualSettings.palettePreset == preset,
                                    onClick = { onSelectPalette(preset) },
                                    label = { Text("${preset.label} (${preset.tag})") },
                                    modifier = Modifier.testTag("forge_palette_${preset.name}")
                                )
                            }
                        }

                        Text("Dynamic Hero Backsplash", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BacksplashMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.visualSettings.backsplashMode == mode,
                                    onClick = { onSelectBacksplashMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("forge_backsplash_${mode.name}")
                                )
                            }
                            OutlinedButton(
                                onClick = onPickCustomBacksplash,
                                modifier = Modifier.testTag("forge_pick_backsplash_button")
                            ) {
                                Text("Pick Desktop Photo")
                            }
                            OutlinedButton(
                                onClick = onOpenOptions,
                                modifier = Modifier.testTag("forge_open_options_button")
                            ) {
                                Text("Options & Speech Endpoints")
                            }
                        }

                        Text("Animation Performance Tier (Low-Resource Tuning)", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnimationTier.entries.forEach { tier ->
                                FilterChip(
                                    selected = state.visualSettings.animationTier == tier,
                                    onClick = { onSelectAnimationTier(tier) },
                                    label = { Text(tier.label) },
                                    modifier = Modifier.testTag("forge_anim_tier_${tier.name}")
                                )
                            }
                        }

                        Text(
                            text = "Poof Speed (${String.format(Locale.US, "%.1fx", state.visualSettings.poofSpeedMultiplier)})",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = state.visualSettings.poofSpeedMultiplier.coerceIn(0.35f, 2.0f),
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
                                    text = "Automatically dials back animations on stress or rapid flicks",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.visualSettings.autoCalmOnFrustration,
                                onCheckedChange = onToggleAutoCalmOnFrustration,
                                modifier = Modifier.testTag("forge_auto_calm_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hands-Free Clap/Whistle/Snap Ring", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = if (state.isAcousticListening) "Live acoustic trigger listening..." else "Recall Forged Ring hands-free at last spot",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.visualSettings.handsFreeRingArmed,
                                onCheckedChange = onToggleHandsFreeArmed,
                                modifier = Modifier.testTag("forge_hands_free_switch")
                            )
                        }
                    }
                }
            }

            // 4. OS Surface & Hardware Integration Console
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "OS SURFACE & SHELF INTEGRATIONS",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        OsIntegrationRow("Quick Settings Tray", "DynaTileService registered in OS shade")
                        OsIntegrationRow("Home Screen Shelf", "PetRockWidgetProvider RemoteViews active")
                        OsIntegrationRow("Share Sheet (ACTION_SEND)", "Accepts & shares text/markdown across apps")
                        OsIntegrationRow("OS Sound / Ringer Mode", state.osAudioProfile)
                        OsIntegrationRow(
                            "OS Clipboard Preview",
                            state.clipboardPreview ?: "Tap Ingest to read system clipboard"
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onIngestClipboard,
                                modifier = Modifier.testTag("forge_ingest_clipboard_button")
                            ) {
                                Text("Ingest Clipboard")
                            }
                            OutlinedButton(onClick = onRefreshOsTelemetry) {
                                Text("Refresh Audio/OS")
                            }
                            OutlinedButton(
                                onClick = onStopAllAudio,
                                modifier = Modifier.testTag("forge_stop_audio_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null)
                                Text(" Stop Audio", modifier = Modifier.padding(start = 4.dp))
                            }
                            Button(
                                onClick = {
                                    if (state.notificationGranted) {
                                        onSendTestNotification()
                                    } else {
                                        onRequestNotificationPermission()
                                    }
                                },
                                modifier = Modifier.testTag("os_notification_button")
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                                Text(
                                    text = if (state.notificationGranted) " Test Alert" else " Enable Alerts",
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
    }
}

@Composable
private fun OsIntegrationRow(label: String, detail: String) {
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
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
