package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Target descriptor passed to [BlockActionDialog] when the operator long-presses
 * any snapshot, doc, squawk, skill, event bus card, or Pet Rock response/message draft.
 */
data class BlockActionTarget(
    val title: String,
    val shareSubject: String,
    val copyPayload: String,
    val onDelete: (() -> Unit)? = null
)

/**
 * Reusable long-press Copy / Share / Delete dialog for any card or block across Dyna.
 */
@Composable
fun BlockActionDialog(
    target: BlockActionTarget?,
    onDismiss: () -> Unit,
    onCopy: (String, String) -> Unit,
    onShare: (String, String) -> Unit
) {
    if (target == null) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = target.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = target.copyPayload.take(220),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onCopy(target.title, target.copyPayload)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("block_action_copy")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Text(" Copy", modifier = Modifier.padding(start = 4.dp))
                    }
                    Button(
                        onClick = {
                            onShare(target.shareSubject, target.copyPayload)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("block_action_share")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Text(" Share", modifier = Modifier.padding(start = 4.dp))
                    }
                }
                if (target.onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            target.onDelete.invoke()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("block_action_delete")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                        Text(" Delete Block", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
