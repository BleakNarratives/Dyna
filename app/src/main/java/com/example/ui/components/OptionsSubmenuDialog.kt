package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.settings.BacksplashMode
import com.example.core.settings.DuressPinConfig
import com.example.core.settings.OpenSourceSpeechConfig
import com.example.core.settings.VoicePersona
import com.example.system.SpeechEndpointProbeResult
import com.example.ui.PendingOverwriteRequest
import com.example.ui.PetRockUiState

/**
 * Options Submenu Dialog:
 * 1. Dual Voice Persona Switcher (`Aether` Male / `Aethra` Female) + Voice Preview
 * 2. Open-Source Speech Endpoints (Faster-Whisper STT, XTTS-v2/Kokoro TTS + Voice Clone ref, Moshi/Qwen2-Audio S2S)
 * 3. Tucked-Away Discreet Safety PIN (entering PIN backwards dispatches Play-compliant check-in draft)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionsSubmenuDialog(
    state: PetRockUiState,
    onDismiss: () -> Unit,
    onSelectPersona: (VoicePersona) -> Unit,
    onTestPersonaVoice: () -> Unit,
    onSaveSpeechConfig: (OpenSourceSpeechConfig) -> Unit,
    onProbeSpeechEndpoints: () -> Unit,
    onPickVoiceCloneAudio: () -> Unit,
    onSelectBacksplashMode: (BacksplashMode) -> Unit,
    onPickCustomBacksplash: () -> Unit,
    onSaveDuressPinConfig: (DuressPinConfig) -> Unit,
    onVerifyPinEntry: (String) -> Unit
) {
    if (!state.optionsDialogVisible) return

    val initialSpeech = state.visualSettings.speechConfig
    val initialPin = state.visualSettings.duressPinConfig

    var sttUrl by remember(initialSpeech.sttEndpointUrl) { mutableStateOf(initialSpeech.sttEndpointUrl) }
    var ttsUrl by remember(initialSpeech.ttsEndpointUrl) { mutableStateOf(initialSpeech.ttsEndpointUrl) }
    var s2sUrl by remember(initialSpeech.s2sEndpointUrl) { mutableStateOf(initialSpeech.s2sEndpointUrl) }
    var cloneRef by remember(initialSpeech.voiceCloneRefLabel) { mutableStateOf(initialSpeech.voiceCloneRefLabel) }
    var bearerToken by remember(initialSpeech.bearerToken) { mutableStateOf(initialSpeech.bearerToken) }

    var showSafetyPinSection by remember { mutableStateOf(false) }
    var pinEnabled by remember(initialPin.enabled) { mutableStateOf(initialPin.enabled) }
    var pinValue by remember(initialPin.pin) { mutableStateOf(initialPin.pin) }
    var pinRecipient by remember(initialPin.recipient) { mutableStateOf(initialPin.recipient) }
    var pinMessage by remember(initialPin.alertMessage) { mutableStateOf(initialPin.alertMessage) }
    var testPinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MeboardMonogram(sizeDp = 28.dp)
                Column {
                    Text(
                        text = "MEBOARD Options & Voice Engine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Active Persona: ${state.visualSettings.voicePersona.displayName} (${state.visualSettings.voicePersona.roleTag})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Aether / Aethra Persona Toggle
                Text(
                    text = "CONVERSATIONAL VOICE PERSONA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoicePersona.entries.forEach { persona ->
                        FilterChip(
                            selected = state.visualSettings.voicePersona == persona,
                            onClick = { onSelectPersona(persona) },
                            label = { Text("${persona.displayName} (${persona.roleTag.substringBefore(" ")})") },
                            leadingIcon = {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("persona_chip_${persona.name}")
                        )
                    }
                }
                OutlinedButton(
                    onClick = onTestPersonaVoice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_persona_voice_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null)
                    Text(
                        text = " Test ${state.visualSettings.voicePersona.displayName} Voice",
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                HorizontalDivider()

                // 1b. Dynamic Backsplash Mode & Custom Photo Picker
                Text(
                    text = "DYNAMIC BACKSPLASH",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BacksplashMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.visualSettings.backsplashMode == mode,
                            onClick = { onSelectBacksplashMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("backsplash_mode_${mode.name}")
                        )
                    }
                    OutlinedButton(
                        onClick = onPickCustomBacksplash,
                        modifier = Modifier.testTag("pick_custom_backsplash_button")
                    ) {
                        Text("Pick Desktop Photo")
                    }
                }

                HorizontalDivider()

                // 2. Open-Source Speech Endpoints
                Text(
                    text = "OPEN-SOURCE VOICE ENDPOINTS (SELF-HOSTED)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Connect Faster-Whisper / Whisper.cpp (STT), Coqui XTTS-v2 / Kokoro / Piper (TTS + Voice Clone), or Moshi / Qwen2-Audio (S2S). Leave blank for native Android speech fallback.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = sttUrl,
                    onValueChange = { sttUrl = it },
                    label = { Text("STT Endpoint (Whisper)") },
                    placeholder = { Text("http://127.0.0.1:8000/v1/audio/transcriptions") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("speech_stt_url_input")
                )
                OutlinedTextField(
                    value = ttsUrl,
                    onValueChange = { ttsUrl = it },
                    label = { Text("TTS / Voice-Clone Endpoint") },
                    placeholder = { Text("http://127.0.0.1:8020/tts_to_audio/") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("speech_tts_url_input")
                )
                OutlinedTextField(
                    value = s2sUrl,
                    onValueChange = { s2sUrl = it },
                    label = { Text("Speech-to-Speech Endpoint (Moshi/Qwen2)") },
                    placeholder = { Text("wss://127.0.0.1:8998/api/chat") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("speech_s2s_url_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = cloneRef,
                        onValueChange = { cloneRef = it },
                        label = { Text("Voice Clone Ref Sample") },
                        placeholder = { Text("ref_voice.wav") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onPickVoiceCloneAudio,
                        modifier = Modifier.testTag("pick_voice_clone_audio_button")
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = "Pick voice reference sample")
                    }
                }
                OutlinedTextField(
                    value = bearerToken,
                    onValueChange = { bearerToken = it },
                    label = { Text("Optional Bearer Token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveSpeechConfig(
                                OpenSourceSpeechConfig(
                                    sttEndpointUrl = sttUrl,
                                    ttsEndpointUrl = ttsUrl,
                                    s2sEndpointUrl = s2sUrl,
                                    voiceCloneRefLabel = cloneRef,
                                    bearerToken = bearerToken
                                )
                            )
                        },
                        modifier = Modifier.testTag("save_speech_endpoints_button")
                    ) {
                        Text("Save Endpoints")
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveSpeechConfig(
                                OpenSourceSpeechConfig(
                                    sttEndpointUrl = sttUrl,
                                    ttsEndpointUrl = ttsUrl,
                                    s2sEndpointUrl = s2sUrl,
                                    voiceCloneRefLabel = cloneRef,
                                    bearerToken = bearerToken
                                )
                            )
                            onProbeSpeechEndpoints()
                        },
                        modifier = Modifier.testTag("probe_speech_endpoints_button")
                    ) {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null)
                        Text(" Probe Live", modifier = Modifier.padding(start = 4.dp))
                    }
                }

                if (state.speechProbes.isNotEmpty()) {
                    SpeechProbeStatusList(state.speechProbes)
                }

                // Clear boundary note regarding call spoofing
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Voice-clone endpoints target local/open-source synthesis servers only. Automated prank phone calls or caller voice spoofing over carrier lines are disabled.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                HorizontalDivider()

                // 3. Tucked-Away Discreet Safety PIN Submenu
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("options_safety_pin_accordion")
                        .clickable { showSafetyPinSection = !showSafetyPinSection }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "Discreet Safety PIN (Secondary)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (initialPin.enabled) "Armed (${initialPin.pin.length} digits)" else "Collapsed • Reversed PIN opens check-in draft",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showSafetyPinSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle Safety PIN settings"
                        )
                    }
                }

                AnimatedVisibility(visible = showSafetyPinSection) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Reversed-PIN Alert", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = pinEnabled,
                                onCheckedChange = { pinEnabled = it },
                                modifier = Modifier.testTag("safety_pin_enable_switch")
                            )
                        }
                        OutlinedTextField(
                            value = pinValue,
                            onValueChange = { pinValue = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("4-8 Digit PIN (non-palindrome)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("safety_pin_value_input")
                        )
                        OutlinedTextField(
                            value = pinRecipient,
                            onValueChange = { pinRecipient = it },
                            label = { Text("Trusted Contact Email (optional)") },
                            placeholder = { Text("trusted.contact@example.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pinMessage,
                            onValueChange = { pinMessage = it },
                            label = { Text("Check-In Draft Message") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveDuressPinConfig(
                                    DuressPinConfig(
                                        enabled = pinEnabled,
                                        pin = pinValue,
                                        recipient = pinRecipient,
                                        alertMessage = pinMessage
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_safety_pin_button")
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null)
                            Text(" Save Safety PIN", modifier = Modifier.padding(start = 6.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = testPinInput,
                                onValueChange = { testPinInput = it.filter { ch -> ch.isDigit() }.take(8) },
                                label = { Text("Enter PIN / Reverse") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("verify_safety_pin_input")
                            )
                            OutlinedButton(
                                onClick = { onVerifyPinEntry(testPinInput) },
                                modifier = Modifier.testTag("verify_safety_pin_button")
                            ) {
                                Text("Verify")
                            }
                        }
                        state.lastPinCheckNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("options_dialog_close_button")
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun SpeechProbeStatusList(probes: List<SpeechEndpointProbeResult>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        probes.forEach { p ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.endpointLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(p.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = if (p.reachable) "LIVE" else "OFFLINE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (p.reachable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Mandatory Non-Destructive Overwrite Confirmation Dialog.
 * Prevents local saves, `READ_ONLY` overrides, or Google Drive pulls from silently overwriting existing files.
 */
@Composable
fun PendingOverwriteDialog(
    request: PendingOverwriteRequest?,
    onSaveSafeCopy: () -> Unit,
    onAuthorizeOverwrite: () -> Unit,
    onCancel: () -> Unit
) {
    if (request == null) return

    AlertDialog(
        onDismissRequest = onCancel,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(
                text = "Overwrite Protection: ${request.docName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = request.detail,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Source: ${request.sourceProvider} • Incoming size: ${request.incomingContent.length} chars",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onSaveSafeCopy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overwrite_save_copy_button")
                ) {
                    Text("Save Non-Destructive Copy")
                }
                Button(
                    onClick = onAuthorizeOverwrite,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overwrite_confirm_button")
                ) {
                    Text("Authorize Overwrite")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("overwrite_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}
