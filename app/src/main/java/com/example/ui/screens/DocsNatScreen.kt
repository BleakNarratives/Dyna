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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.core.helper.HidePrivilege
import com.example.core.helper.StegoCodec
import com.example.data.local.DocEntity
import com.example.data.local.NatSnapshotEntity
import com.example.ui.PetRockUiState
import com.example.ui.components.BlockActionDialog
import com.example.ui.components.BlockActionTarget
import com.example.ui.components.PoofMachineText
import com.example.ui.components.ProvideScrollPoofEnvironment
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dynamic Docs, Persistent SQLite Vector Search, Case-Sensitive `/.hidefiles` Vault Policy,
 * Steganography Provenance Codec, Pre+Post Double-Check Sync Ledger, and NAT Intent Version Control.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocsNatScreen(
    state: PetRockUiState,
    onVectorQueryChange: (String) -> Unit,
    onSelectDoc: (String) -> Unit,
    onSaveDoc: (String, String, Boolean, Boolean) -> Unit,
    onCopyDoc: (DocEntity) -> Unit,
    onSyncAllDocs: () -> Unit,
    onToggleRevealHiddenFiles: () -> Unit,
    onApplyStego: (String) -> Unit,
    onInspectStego: () -> Unit,
    onStripStego: () -> Unit,
    onCreateSnapshot: (String) -> Unit,
    onInspectDiff: (NatSnapshotEntity) -> Unit,
    onRollbackSnapshot: (NatSnapshotEntity) -> Unit,
    onCopyBlock: (String, String) -> Unit,
    onShareBlock: (String, String) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onDeleteDoc: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDoc = state.visibleDocs.firstOrNull { it.docName == state.selectedDocName }
        ?: state.visibleDocs.firstOrNull()

    var editorText by remember(activeDoc?.docName, activeDoc?.contentHash) {
        mutableStateOf(activeDoc?.content.orEmpty())
    }
    var stegoPayload by remember { mutableStateOf("") }
    var newSnapshotIntent by remember { mutableStateOf("") }
    var activeBlockMenu by remember { mutableStateOf<BlockActionTarget?>(null) }
    val timeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    LaunchedEffect(activeDoc?.docName, activeDoc?.content) {
        if (activeDoc != null) {
            editorText = activeDoc.content
        }
    }

    BlockActionDialog(
        target = activeBlockMenu,
        onDismiss = { activeBlockMenu = null },
        onCopy = onCopyBlock,
        onShare = onShareBlock
    )

    val listState = rememberLazyListState()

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
                    .testTag("docs_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Helper Persistent Vector Database Search Bar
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "SQLITE VECTOR DB (${state.persistedVectorCount} BLOBS)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "128-dim binary embeddings • Pre+Post sync verified",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = onSyncAllDocs,
                                modifier = Modifier.testTag("sync_all_docs_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null)
                                Text(" Sync All", modifier = Modifier.padding(start = 6.dp))
                            }
                        }

                        OutlinedTextField(
                            value = state.vectorQuery,
                            onValueChange = onVectorQueryChange,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text("Search docs, Sherpa files, skills, NAT...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vector_search_input")
                        )

                        if (state.vectorHits.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.vectorHits.take(4).forEach { hit ->
                                    Surface(
                                        onClick = {
                                            if (hit.kind == "DOC") onSelectDoc(hit.title)
                                        },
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
                                                Text(
                                                    text = "[${hit.kind}] ${hit.title}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = hit.snippet,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = "${(hit.score * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Tracked Doc Selector Chips + /.hidefiles Lock Toggle
            item {
                val hiddenCount = (state.docs.size - state.visibleDocs.size).coerceAtLeast(0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.revealHiddenFiles,
                        onClick = onToggleRevealHiddenFiles,
                        leadingIcon = {
                            Icon(
                                imageVector = if (state.revealHiddenFiles) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text(
                                if (state.revealHiddenFiles) "/.hidefiles: OPEN"
                                else "/.hidefiles ($hiddenCount hidden)"
                            )
                        },
                        modifier = Modifier.testTag("toggle_hidefiles_chip")
                    )
                    state.visibleDocs.forEach { doc ->
                        val isHiddenRule = state.hidefilesPolicy.isHidden(doc.docName)
                        FilterChip(
                            selected = doc.docName == activeDoc?.docName,
                            onClick = { onSelectDoc(doc.docName) },
                            leadingIcon = if (isHiddenRule) {
                                { Icon(Icons.Rounded.VisibilityOff, contentDescription = "Hidden by /.hidefiles") }
                            } else null,
                            label = {
                                val dirtyDot = if (doc.isDirty) " •" else ""
                                Text("${doc.docName}$dirtyDot")
                            },
                            modifier = Modifier.testTag("doc_chip_${doc.docName}")
                        )
                    }
                }
            }

            // 3. Active Doc Editor + Helper Gate + /.hidefiles Privilege & Steganography
            if (activeDoc != null) {
                val activePrivilege = state.hidefilesPolicy.privilegeFor(activeDoc.docName)
                val hasStego = StegoCodec.hasWatermark(activeDoc.content)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_doc_card")
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    activeBlockMenu = BlockActionTarget(
                                        title = activeDoc.docName,
                                        shareSubject = activeDoc.docName,
                                        copyPayload = editorText,
                                        onDelete = { onDeleteDoc(activeDoc.docName) }
                                    )
                                }
                            ),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    PoofMachineText(
                                        text = "${activeDoc.docName} (v${activeDoc.version})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        triggerKey = activeDoc.docName
                                    )
                                    Text(
                                        text = "Hash ${activeDoc.contentHash} • ${activePrivilege.name} • Stego: ${if (hasStego) "PRESENT" else "NONE"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (activePrivilege != HidePrivilege.OPERATOR) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { onCopyDoc(activeDoc) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_clipboard_copy)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onShareBlock(activeDoc.docName, editorText) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Rounded.Share,
                                            contentDescription = "Share document"
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = editorText,
                                onValueChange = { editorText = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                minLines = 7,
                                maxLines = 14,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("doc_editor_field")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSaveDoc(activeDoc.docName, editorText, true, false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("save_doc_with_snapshot_button")
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = null)
                                    Text(" Snapshot + Save", modifier = Modifier.padding(start = 6.dp))
                                }
                                OutlinedButton(
                                    onClick = { onSaveDoc(activeDoc.docName, editorText, false, false) },
                                    modifier = Modifier.testTag("save_doc_button")
                                ) {
                                    Text("Save")
                                }
                            }

                            // Steganography Zero-Width Tagging Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = stegoPayload,
                                    onValueChange = { stegoPayload = it },
                                    placeholder = { Text("Stego watermark tag...") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stego_payload_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        onApplyStego(stegoPayload)
                                        stegoPayload = ""
                                    },
                                    modifier = Modifier.testTag("stego_stamp_button")
                                ) {
                                    Text("Stamp")
                                }
                                OutlinedButton(
                                    onClick = onInspectStego,
                                    modifier = Modifier.testTag("stego_inspect_button")
                                ) {
                                    Text("Inspect")
                                }
                                if (hasStego) {
                                    OutlinedButton(onClick = onStripStego) {
                                        Text("Strip")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Pre/Post Sync Double-Check Audit Ledger
            if (state.syncAudits.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "PRE + POST SYNC DOUBLE-CHECK LEDGER",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            state.syncAudits.take(3).forEach { audit ->
                                Text(
                                    text = "[${timeFmt.format(Date(audit.createdAtMs))}] Pre:${if (audit.preCheckPassed) "OK" else "FAIL"} Post:${if (audit.postCheckPassed) "OK" else "FAIL"} (${audit.providerTarget}) — ${audit.summary}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            // 5. NAT Snapshots & Intent Version Control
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
                        Text(
                            text = "NAT SNAPSHOTS • Hold block to Copy / Share / Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newSnapshotIntent,
                                onValueChange = { newSnapshotIntent = it },
                                placeholder = { Text("Intent tag (e.g. Before Mikey QRD edit)") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nat_intent_input")
                            )
                            Button(
                                onClick = {
                                    onCreateSnapshot(newSnapshotIntent)
                                    newSnapshotIntent = ""
                                },
                                modifier = Modifier.testTag("commit_nat_button")
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null)
                                Text(" Commit", modifier = Modifier.padding(start = 4.dp))
                            }
                        }

                        state.activeDiff?.let { diff ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "DIFF vs '${diff.intentTag}' (+${diff.addedLines}/-${diff.removedLines})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    diff.previewLines.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(state.snapshots, key = { it.id }) { snap ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snapshot_card_item")
                        .testTag("snapshot_card_${snap.id}")
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                activeBlockMenu = BlockActionTarget(
                                    title = snap.intentTag,
                                    shareSubject = "NAT Snapshot: ${snap.intentTag}",
                                    copyPayload = "${snap.id} • by ${snap.authorAgent} • ${snap.docCount} docs\n${snap.intentTag}",
                                    onDelete = { onDeleteSnapshot(snap.id) }
                                )
                            }
                        ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PoofMachineText(
                                text = snap.intentTag,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                                triggerKey = snap.id
                            )
                            Text(
                                text = timeFmt.format(Date(snap.createdAtMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${snap.id} • by ${snap.authorAgent} • ${snap.docCount} docs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onInspectDiff(snap) }) {
                                Text("Diff")
                            }
                            Button(onClick = { onRollbackSnapshot(snap) }) {
                                Text("Rollback")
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
