package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiActionIntent
import com.example.core.bus.EventSeverity
import com.example.core.settings.VoicePersona
import com.example.ui.PetRockUiState
import com.example.ui.components.BlockActionDialog
import com.example.ui.components.BlockActionTarget
import com.example.ui.components.ConnectivityBadge
import com.example.ui.components.DynamicBacksplash
import com.example.ui.components.HelperAuditCard
import com.example.ui.components.MeboardMonogram
import com.example.ui.components.OfflineSampleAiBanner
import com.example.ui.components.PetRockCanvas
import com.example.ui.components.PoofMachineText
import com.example.ui.components.ProvideScrollPoofEnvironment
import com.example.ui.components.TerminalCursorPulseBar
import com.example.ui.components.computeSwarmPulseTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Primary Entry Screen: Pet Rock 2027 Tactile Switchboard & Live SystemEventBus.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwitchboardScreen(
    state: PetRockUiState,
    onTapRock: () -> Unit,
    onLongPressWhoopie: () -> Unit,
    onCycleFace: () -> Unit,
    onSherpaLocalScout: () -> Unit,
    onSherpaPickExternalFolder: () -> Unit,
    onCommandChange: (String) -> Unit,
    onSubmitCommand: (String?) -> Unit,
    onVoiceToggle: () -> Unit,
    onClipboardIngest: () -> Unit,
    onConfirmRollback: () -> Unit,
    onDismissRollback: () -> Unit,
    onNavigateDocs: () -> Unit,
    onCopyBlock: (String, String) -> Unit,
    onShareBlock: (String, String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onDismissAiResponse: () -> Unit,
    onTogglePersona: () -> Unit,
    onOpenOptions: () -> Unit,
    onCaptureGeoAnchor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val persona = state.visualSettings.voicePersona
    val pendingDeltas = state.rcloneRemotes.sumOf { it.pendingQueueCount }
    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    val listState = rememberLazyListState()
    var activeBlockMenu by remember { mutableStateOf<BlockActionTarget?>(null) }

    val swarmTelemetry = computeSwarmPulseTelemetry(
        onlineNodes = state.swarmNodes.count { it.status == "ONLINE" },
        totalNodes = state.swarmNodes.size,
        pendingRcloneDeltas = pendingDeltas,
        recentEventCount = state.recentEvents.size,
        helperApproved = state.lastHelperReport?.approved ?: true,
        isOnline = state.isOnline
    )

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
                    .testTag("switchboard_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Hero Pet Rock 2027 Switchboard Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        DynamicBacksplash(
                            mode = state.visualSettings.backsplashMode,
                            customImagePath = state.visualSettings.customBacksplashPath,
                            azimuthDeg = state.liveAzimuthDeg,
                            pitchDeg = state.livePitchDeg,
                            mood = state.petMood,
                            isOnline = state.isOnline,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    MeboardMonogram(sizeDp = 34.dp)
                                    Column {
                                        Text(
                                            text = "MEBOARD ${persona.displayName.uppercase()} // ${state.petMode.label.uppercase()}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (persona == VoicePersona.AETHER) "Male Voice Core" else "Female Voice Core",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ConnectivityBadge(isOnline = state.isOnline, pendingDeltas = pendingDeltas)
                                    IconButton(
                                        onClick = onOpenOptions,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("open_options_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Open Options & Voice Endpoints",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                PetRockCanvas(
                                    mood = state.petMood,
                                    mode = state.petMode,
                                    face = state.petFace,
                                    tapCount = state.rockTapCount,
                                    squishPulse = state.whoopieSquishPulse,
                                    onTap = onTapRock,
                                    onLongPressWhoopie = onLongPressWhoopie,
                                    sizeDp = 108.dp,
                                    frustrationThrottled = state.frustrationThrottled
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PoofMachineText(
                                        text = "${state.petMode.label} • ${state.petMood.name}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    PoofMachineText(
                                        text = state.rockStatusLine,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Docs: ${state.docs.size} • Vectors: ${state.persistedVectorCount} • Face: ${state.petFace.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        text = "Poke rock to cycle mode • Hold rock for Whoopie Cushion",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Natural Language + Walkie-Talkie Voice Switchboard Bar (above the fold on compact screens)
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
                            Text(
                                text = "MEBOARD ${persona.displayName.uppercase()} SWITCHBOARD",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = onTogglePersona,
                                label = { Text("${persona.displayName} (${persona.roleTag.substringBefore(" ")})") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("switchboard_persona_toggle")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.commandInput,
                                onValueChange = onCommandChange,
                                placeholder = { Text("Sync docs, squawk rumor, rollback last...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nl_command_input")
                            )

                            FilledIconButton(
                                onClick = onVoiceToggle,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = if (state.isListeningVoice) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    }
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_ptt_button")
                            ) {
                                Icon(
                                    imageVector = if (state.isListeningVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.cd_voice_ptt)
                                )
                            }

                            FilledIconButton(
                                onClick = { onSubmitCommand(state.commandInput) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("send_nl_command_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = "Execute MEBOARD command"
                                )
                            }
                        }

                        if (!state.voiceError.isNullOrBlank()) {
                            Text(
                                text = state.voiceError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        // Dual-channel Terminal Cursor Proximity Heartbeat & Swarm Health Strip
                        TerminalCursorPulseBar(
                            telemetry = swarmTelemetry,
                            isHardwareNear = state.isHardwareNear,
                            animationTier = state.visualSettings.animationTier
                        )

                        // Touch-friendly 48dp+ quick command & Sherpa chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = onSherpaLocalScout,
                                label = { Text("Sherpa Vault") },
                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_sherpa_scout")
                            )
                            AssistChip(
                                onClick = onSherpaPickExternalFolder,
                                label = { Text("Mount SAF") },
                                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_sherpa_saf")
                            )
                            AssistChip(
                                onClick = { onSubmitCommand("sync docs") },
                                label = { Text("Sync Docs") },
                                leadingIcon = { Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_sync_docs")
                            )
                            AssistChip(
                                onClick = { onSubmitCommand("run helper audit") },
                                label = { Text("Helper Audit") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_helper_audit")
                            )
                            AssistChip(
                                onClick = { onSubmitCommand("save snapshot checkpoint") },
                                label = { Text("NAT Snapshot") },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_nat_snapshot")
                            )
                            AssistChip(
                                onClick = { onSubmitCommand("rollback to last checkpoint") },
                                label = { Text("Rollback Last") },
                                modifier = Modifier.testTag("chip_rollback_last")
                            )
                            AssistChip(
                                onClick = onCycleFace,
                                label = { Text("Face") },
                                leadingIcon = { Icon(Icons.Rounded.Mood, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_cycle_face")
                            )
                            AssistChip(
                                onClick = onCaptureGeoAnchor,
                                label = { Text("Geo Anchor") },
                                leadingIcon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("chip_geo_anchor")
                            )
                            IconButton(
                                onClick = onClipboardIngest,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clipboard_ingest_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = stringResource(R.string.cd_clipboard_ingest)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Mandatory Offline AI Sample Mode Disclosure
            item {
                OfflineSampleAiBanner()
            }

            // 4. Natural-Language Rollback Confirmation Gate
            item {
                AnimatedVisibility(visible = state.pendingRollbackCandidate != null) {
                    state.pendingRollbackCandidate?.let { candidate ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "NAT ROLLBACK CANDIDATE READY",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "${candidate.snapshot.intentTag} (${(candidate.confidence * 100).toInt()}% match)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = candidate.reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onConfirmRollback,
                                        modifier = Modifier.testTag("confirm_nl_rollback_button")
                                    ) {
                                        Text("Apply Rollback")
                                    }
                                    OutlinedButton(onClick = onDismissRollback) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Last Sample AI Response + Message Draft Share / Long-Press Actions
            item {
                state.lastAiResponse?.let { ai ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_response_card")
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    activeBlockMenu = BlockActionTarget(
                                        title = ai.headline,
                                        shareSubject = ai.headline,
                                        copyPayload = ai.body,
                                        onDelete = onDismissAiResponse
                                    )
                                }
                            ),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ai.headline,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { onCopyBlock(ai.headline, ai.body) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy response")
                                    }
                                    IconButton(
                                        onClick = { onShareBlock(ai.headline, ai.body) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("ai_response_share_button")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share response")
                                    }
                                }
                            }
                            Text(
                                text = ai.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (ai.recommendedAction is AiActionIntent.DraftMessage) {
                                        "Ready to Share to Contacts / SMS • Long-press card for options"
                                    } else {
                                        "Hold card to Copy, Share, or Dismiss"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (ai.vectorContext.isNotEmpty()) {
                                    OutlinedButton(onClick = onNavigateDocs) {
                                        Text("Open Docs")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Helper Pre/Post Verification Card
            item {
                state.lastHelperReport?.let { report ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    activeBlockMenu = BlockActionTarget(
                                        title = "Helper Audit",
                                        shareSubject = "Dyna Helper Audit",
                                        copyPayload = report.summary
                                    )
                                }
                            )
                    ) {
                        HelperAuditCard(report = report)
                    }
                }
            }

            // 7. System Event Bus Live Stream (long-press any card to Copy / Share / Delete)
            item {
                Text(
                    text = "SYSTEM EVENT BUS (${state.recentEvents.size}) • Hold block to Copy/Share/Delete",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(state.recentEvents.take(15), key = { it.id }) { event ->
                val tint = when (event.severity) {
                    EventSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                    EventSeverity.WARN -> MaterialTheme.colorScheme.secondary
                    EventSeverity.INFO -> MaterialTheme.colorScheme.primary
                    EventSeverity.TRACE -> MaterialTheme.colorScheme.tertiary
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .testTag("event_card_${event.id}")
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                activeBlockMenu = BlockActionTarget(
                                    title = "${event.topic} • ${event.sourceNode}",
                                    shareSubject = "Dyna Event: ${event.topic}",
                                    copyPayload = event.summary,
                                    onDelete = { onDeleteEvent(event.id) }
                                )
                            }
                        ),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            PoofMachineText(
                                text = "${event.topic} • ${event.sourceNode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                fontWeight = FontWeight.Bold,
                                triggerKey = event.id
                            )
                            PoofMachineText(
                                text = event.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                triggerKey = event.id
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = timeFmt.format(Date(event.timestampMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
    }
}
