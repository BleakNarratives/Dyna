package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.settings.RcloneCliOptions
import com.example.data.local.RcloneRemoteEntity
import com.example.system.DriveFileItem
import com.example.ui.PetRockUiState
import com.example.ui.components.BlockActionDialog
import com.example.ui.components.BlockActionTarget
import com.example.ui.components.GeoTagAnchorCard
import com.example.ui.components.GoogleDriveVaultCard
import com.example.ui.components.PoofMachineText
import com.example.ui.components.ProvideScrollPoofEnvironment
import com.example.ui.components.RcloneVerboseDeckCard
import com.example.ui.components.WaybackArchiveCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Cartographer Walkie-Talkie Squawk Box, Google Drive Live Vault, Wayback Machine (archive.org),
 * Geo-Tag & AR Anchors, All-Provider Rclone Deck, and Multi-Device Swarm Hive Mind screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SquawkSwarmScreen(
    state: PetRockUiState,
    onSelectChannel: (String) -> Unit,
    onSendSquawk: (String, Boolean) -> Unit,
    onVoiceToggle: () -> Unit,
    onToggleRogerBeep: () -> Unit,
    onToggleTts: () -> Unit,
    onStopAllAudio: () -> Unit,
    onVerifyRclonePlan: (RcloneRemoteEntity) -> Unit,
    onCopyRcloneCommand: (RcloneRemoteEntity) -> Unit,
    onUpdateRcloneOptions: (RcloneCliOptions) -> Unit,
    onAddCustomRemote: (String, String, String, String) -> Unit,
    onDeleteRcloneRemote: (String) -> Unit,
    onAuthorizeDrive: () -> Unit,
    onSignInCredentialManager: () -> Unit,
    onSetManualDriveToken: (String) -> Unit,
    onSearchDrive: (String) -> Unit,
    onPullDriveFile: (DriveFileItem) -> Unit,
    onPushSelectedDocToDrive: () -> Unit,
    onCheckWayback: (String) -> Unit,
    onArchiveToWayback: (String) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCaptureGeoAnchor: (String) -> Unit,
    onOpenMapsPin: () -> Unit,
    onRegisterSwarmNode: (String, String, String) -> Unit,
    onRemoveSwarmNode: (String) -> Unit,
    onFlushSync: () -> Unit,
    onCopyBlock: (String, String) -> Unit,
    onShareBlock: (String, String) -> Unit,
    onDeleteSquawk: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var squawkDraft by remember { mutableStateOf("") }
    var appendToRumors by remember { mutableStateOf(true) }
    var activeBlockMenu by remember { mutableStateOf<BlockActionTarget?>(null) }
    var showAddNode by remember { mutableStateOf(false) }
    var nodeIdDraft by remember { mutableStateOf("") }
    var nodePlatformDraft by remember { mutableStateOf("") }
    var nodeRoleDraft by remember { mutableStateOf("") }
    val channels = listOf("CARTOGRAPHER", "RUMORS", "SYNTAX-SCOUT", "OPERATOR")
    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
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
                    .testTag("squawk_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Cartographer Walkie-Talkie Radio Controls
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
                                Icon(
                                    Icons.Rounded.CellTower,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "CARTOGRAPHER SQUAWK BOX",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Text(
                                text = state.osAudioProfile,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            channels.forEach { ch ->
                                FilterChip(
                                    selected = state.activeChannel == ch,
                                    onClick = { onSelectChannel(ch) },
                                    label = { Text(ch) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = squawkDraft,
                                onValueChange = { squawkDraft = it },
                                placeholder = { Text("Transmit walkie-talkie squawk or rumor...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("squawk_input")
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
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (state.isListeningVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.cd_voice_ptt)
                                )
                            }
                            Button(
                                onClick = {
                                    onSendSquawk(squawkDraft, appendToRumors)
                                    squawkDraft = ""
                                },
                                modifier = Modifier.testTag("send_squawk_button")
                            ) {
                                Text("TX")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = appendToRumors,
                                    onCheckedChange = { appendToRumors = it }
                                )
                                Text("Log to rumors.md", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Roger beep", modifier = Modifier.padding(end = 4.dp))
                                    Switch(checked = state.rogerBeepEnabled, onCheckedChange = { onToggleRogerBeep() })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "TTS speech", modifier = Modifier.padding(end = 4.dp))
                                    Switch(checked = state.ttsEnabled, onCheckedChange = { onToggleTts() })
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Hold any squawk card to Copy / Share / Delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onStopAllAudio,
                                modifier = Modifier.testTag("squawk_stop_audio_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null)
                                Text(" Stop Audio", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
            }

            // 2. Recent Squawk Transmissions
            items(state.squawks.take(8), key = { it.id }) { msg ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("squawk_card_${msg.id}")
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                activeBlockMenu = BlockActionTarget(
                                    title = "[${msg.channel}] ${msg.callsign}",
                                    shareSubject = "Squawk from ${msg.callsign} [${msg.channel}]",
                                    copyPayload = msg.message,
                                    onDelete = { onDeleteSquawk(msg.id) }
                                )
                            }
                        ),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            PoofMachineText(
                                text = "[${msg.channel}] ${msg.callsign}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (msg.isOutgoing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                triggerKey = msg.id
                            )
                            PoofMachineText(
                                text = msg.message,
                                style = MaterialTheme.typography.bodyMedium,
                                triggerKey = msg.id
                            )
                        }
                        Text(
                            text = timeFmt.format(Date(msg.createdAtMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. Google Drive OAuth Live Vault, Wayback Machine & Geo-Tag Anchors
            item {
                GoogleDriveVaultCard(
                    state = state,
                    onAuthorizeDrive = onAuthorizeDrive,
                    onSignInCredentialManager = onSignInCredentialManager,
                    onSetManualDriveToken = onSetManualDriveToken,
                    onSearchDrive = onSearchDrive,
                    onPullDriveFile = onPullDriveFile,
                    onPushSelectedDocToDrive = onPushSelectedDocToDrive
                )
            }

            item {
                WaybackArchiveCard(
                    state = state,
                    onCheckWayback = onCheckWayback,
                    onArchiveToWayback = onArchiveToWayback
                )
            }

            item {
                GeoTagAnchorCard(
                    state = state,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onCaptureGeoAnchor = onCaptureGeoAnchor,
                    onOpenMapsPin = onOpenMapsPin
                )
            }

            // 4. Rclone Ecosystem Remotes & Verbose CLI Deck
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RCLONE STORAGE PROVIDERS (${state.rcloneRemotes.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(onClick = onFlushSync) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null)
                        Text(" Flush Queue", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            item {
                RcloneVerboseDeckCard(
                    opts = state.visualSettings.rcloneOptions,
                    transcript = state.rcloneTranscript,
                    onUpdateOptions = onUpdateRcloneOptions,
                    onAddCustomRemote = onAddCustomRemote
                )
            }

            items(state.rcloneRemotes, key = { it.remoteName }) { remote ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rclone_remote_${remote.remoteName}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${remote.remoteName} (${remote.providerType}/${remote.syncMode})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = remote.remotePath,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Status: ${remote.lastStatus} • Queue: ${remote.pendingQueueCount} delta(s)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (remote.pendingQueueCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            }
                            if (remote.remoteName != "local-whr" && remote.remoteName != "gdrive-vault") {
                                IconButton(
                                    onClick = { onDeleteRcloneRemote(remote.remoteName) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove remote ${remote.remoteName}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onVerifyRclonePlan(remote) },
                                modifier = Modifier.testTag("rclone_verify_${remote.remoteName}")
                            ) {
                                Icon(Icons.Rounded.Verified, contentDescription = null)
                                Text(" Verify", modifier = Modifier.padding(start = 4.dp))
                            }
                            OutlinedButton(
                                onClick = { onCopyRcloneCommand(remote) },
                                modifier = Modifier.testTag("rclone_copy_${remote.remoteName}")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_clipboard_copy))
                                Text(" Copy CLI", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
            }

            // 5. Dynamic Multi-Device Swarm Hive Mind Nodes
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SWARM HIVE MIND NODES (${state.swarmNodes.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    OutlinedButton(onClick = { showAddNode = !showAddNode }) {
                        Text(if (showAddNode) "Close" else "+ Add Node")
                    }
                }
            }

            if (showAddNode) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = nodeIdDraft,
                                onValueChange = { nodeIdDraft = it },
                                label = { Text("Node ID (e.g. workstation-01)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = nodePlatformDraft,
                                onValueChange = { nodePlatformDraft = it },
                                label = { Text("Platform / OS") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = nodeRoleDraft,
                                onValueChange = { nodeRoleDraft = it },
                                label = { Text("Role / Endpoint") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onRegisterSwarmNode(nodeIdDraft, nodePlatformDraft, nodeRoleDraft)
                                    nodeIdDraft = ""
                                    nodePlatformDraft = ""
                                    nodeRoleDraft = ""
                                    showAddNode = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Register Dynamic Node")
                            }
                        }
                    }
                }
            }

            items(state.swarmNodes, key = { it.nodeId }) { node ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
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
                                text = "${node.nodeId} [${node.platform}]",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = node.role,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (node.memoryFootprintMb > 0) "${node.status} • ${node.memoryFootprintMb}MB" else node.status,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (node.status == "ONLINE") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (node.status != "ONLINE") {
                                IconButton(
                                    onClick = { onRemoveSwarmNode(node.nodeId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove node ${node.nodeId}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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
