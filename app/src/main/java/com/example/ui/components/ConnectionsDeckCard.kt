package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.settings.RcloneCliOptions
import com.example.system.DriveFileItem
import com.example.ui.PetRockUiState
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Modular deck hosting live cloud & spatial integrations inside [SquawkSwarmScreen]:
 * 1. Google Drive OAuth & REST v3 Vault Bridge (`drive.readonly` + `drive.file`)
 * 2. Internet Archive / Wayback Machine (`archive.org`) lookup & Save-Page-Now
 * 3. Geo-Tagging, Spatial Cache & AR Anchor Compass + Google Maps pin
 * 4. Verbose Rclone CLI Flag Deck & Inline Custom Remote Builder
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleDriveVaultCard(
    state: PetRockUiState,
    onAuthorizeDrive: () -> Unit,
    onSignInCredentialManager: () -> Unit,
    onSetManualDriveToken: (String) -> Unit,
    onSearchDrive: (String) -> Unit,
    onPullDriveFile: (DriveFileItem) -> Unit,
    onPushSelectedDocToDrive: () -> Unit
) {
    var driveQuery by remember { mutableStateOf("") }
    var showTokenInput by remember { mutableStateOf(false) }
    var manualToken by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drive_bridge_card"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "GOOGLE DRIVE LIVE VAULT (OAUTH)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = if (state.driveConnected) "CONNECTED" else "STANDBY",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (state.driveConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = state.driveStatusNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSignInCredentialManager,
                    modifier = Modifier.testTag("credential_manager_signin_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null)
                    Text(" Google 1-Tap Sign-In", modifier = Modifier.padding(start = 4.dp))
                }
                Button(
                    onClick = onAuthorizeDrive,
                    modifier = Modifier.testTag("drive_authorize_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null)
                    Text(
                        text = if (state.driveConnected) " Re-Authorize" else " Authorize Drive",
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
                OutlinedButton(
                    onClick = { showTokenInput = !showTokenInput },
                    modifier = Modifier.testTag("drive_toggle_token_button")
                ) {
                    Text(if (showTokenInput) "Hide Token" else "Paste OAuth Token")
                }
                if (state.driveConnected) {
                    OutlinedButton(
                        onClick = onPushSelectedDocToDrive,
                        modifier = Modifier.testTag("drive_push_selected_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                        Text(" Push Safe Copy", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }

            AnimatedVisibility(visible = showTokenInput) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualToken,
                        onValueChange = { manualToken = it },
                        placeholder = { Text("OAuth Bearer token...") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onSetManualDriveToken(manualToken)
                            showTokenInput = false
                        }
                    ) {
                        Text("Connect")
                    }
                }
            }

            if (state.driveConnected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = driveQuery,
                        onValueChange = { driveQuery = it },
                        placeholder = { Text("Filter Drive filenames (e.g. MRD, crypt)...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drive_search_input")
                    )
                    OutlinedButton(onClick = { onSearchDrive(driveQuery) }) {
                        Text("List")
                    }
                }

                if (state.driveFiles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.driveFiles.take(6).forEach { file ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${file.mimeType} • ${file.sizeBytes}B",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(onClick = { onPullDriveFile(file) }) {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                        Text(" Pull", modifier = Modifier.padding(start = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaybackArchiveCard(
    state: PetRockUiState,
    onCheckWayback: (String) -> Unit,
    onArchiveToWayback: (String) -> Unit
) {
    var targetUrl by remember { mutableStateOf("https://archive.org") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wayback_bridge_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "ARCHIVE.ORG / WAYBACK MACHINE BRIDGE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            OutlinedTextField(
                value = targetUrl,
                onValueChange = { targetUrl = it },
                label = { Text("URL to Inspect or Save-Page-Now") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wayback_url_input")
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCheckWayback(targetUrl) },
                    modifier = Modifier.testTag("wayback_lookup_button")
                ) {
                    Text("Check Snapshot")
                }
                Button(
                    onClick = { onArchiveToWayback(targetUrl) },
                    modifier = Modifier.testTag("wayback_save_button")
                ) {
                    Icon(Icons.Rounded.Archive, contentDescription = null)
                    Text(" Save Page Now", modifier = Modifier.padding(start = 4.dp))
                }
            }
            state.waybackResult?.let { res ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(res.detail, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        res.archivedUrl?.let { url ->
                            Text(url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeoTagAnchorCard(
    state: PetRockUiState,
    onRequestLocationPermission: () -> Unit,
    onCaptureGeoAnchor: (String) -> Unit,
    onOpenMapsPin: () -> Unit
) {
    var anchorLabel by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("geo_anchor_card"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "GEO-TAG & AR GRAFFITI ANCHORS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = "HDG ${state.liveAzimuthDeg}° • PITCH ${state.livePitchDeg}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = anchorLabel,
                onValueChange = { anchorLabel = it },
                placeholder = { Text("Anchor label (e.g. Basecamp Gate, Drop #4)...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("geo_anchor_label_input")
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.hasLocationPermission) {
                    OutlinedButton(
                        onClick = onRequestLocationPermission,
                        modifier = Modifier.testTag("request_location_button")
                    ) {
                        Text("Grant GPS")
                    }
                }
                Button(
                    onClick = {
                        onCaptureGeoAnchor(anchorLabel)
                        anchorLabel = ""
                    },
                    modifier = Modifier.testTag("capture_geo_anchor_button")
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null)
                    Text(" Cache Anchor", modifier = Modifier.padding(start = 4.dp))
                }
                if (state.lastSpatialAnchor?.latitude != null) {
                    OutlinedButton(onClick = onOpenMapsPin) {
                        Icon(Icons.Rounded.Map, contentDescription = null)
                        Text(" Google Maps", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }

            state.lastSpatialAnchor?.let { snap ->
                Text(
                    text = "Cached: ${snap.formatCoordTag()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun RcloneVerboseDeckCard(
    opts: RcloneCliOptions,
    transcript: String,
    onUpdateOptions: (RcloneCliOptions) -> Unit,
    onAddCustomRemote: (String, String, String, String) -> Unit
) {
    var showAddForm by remember { mutableStateOf(false) }
    var remoteName by remember { mutableStateOf("") }
    var providerType by remember { mutableStateOf("box") }
    var remotePath by remember { mutableStateOf("box:MEBOARD/Drop") }
    var syncMode by remember { mutableStateOf("copy") }

    val presets = listOf("box", "mega", "archive.org", "telegram", "onedrive", "drive", "dropbox", "s3", "sftp")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rclone_verbose_deck_card"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "VERBOSE RCLONE CLI FLAGS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedButton(
                    onClick = { showAddForm = !showAddForm },
                    modifier = Modifier.testTag("toggle_add_remote_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" Add Remote", modifier = Modifier.padding(start = 4.dp))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = opts.verbose,
                    onClick = { onUpdateOptions(opts.copy(verbose = !opts.verbose)) },
                    label = { Text("--verbose") },
                    modifier = Modifier.testTag("rclone_flag_verbose")
                )
                FilterChip(
                    selected = opts.dryRun,
                    onClick = { onUpdateOptions(opts.copy(dryRun = !opts.dryRun)) },
                    label = { Text("--dry-run") },
                    modifier = Modifier.testTag("rclone_flag_dryrun")
                )
                FilterChip(
                    selected = opts.resilient,
                    onClick = { onUpdateOptions(opts.copy(resilient = !opts.resilient)) },
                    label = { Text("--resilient") }
                )
                FilterChip(
                    selected = opts.checkFirst,
                    onClick = { onUpdateOptions(opts.copy(checkFirst = !opts.checkFirst)) },
                    label = { Text("--check-first") }
                )
                FilterChip(
                    selected = opts.checksum,
                    onClick = { onUpdateOptions(opts.copy(checksum = !opts.checksum)) },
                    label = { Text("--checksum") }
                )
            }

            AnimatedVisibility(visible = showAddForm) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = providerType == preset,
                                onClick = {
                                    providerType = preset
                                    remotePath = "$preset:MEBOARD/Sync"
                                },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = remoteName,
                        onValueChange = { remoteName = it },
                        label = { Text("Remote Alias (e.g. mega-backup)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = remotePath,
                        onValueChange = { remotePath = it },
                        label = { Text("Remote Target Path") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("bisync", "sync", "copy").forEach { mode ->
                            FilterChip(
                                selected = syncMode == mode,
                                onClick = { syncMode = mode },
                                label = { Text(mode) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onAddCustomRemote(remoteName, providerType, remotePath, syncMode)
                            remoteName = ""
                            showAddForm = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Remote Target")
                    }
                }
            }

            if (transcript.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = transcript,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}
