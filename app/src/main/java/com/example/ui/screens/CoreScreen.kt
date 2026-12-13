package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatEntry
import com.example.data.CoreVisualState
import com.example.ui.components.HolographicCoreCanvas
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.TacticalAmber
import com.example.viewmodel.AiResponseState
import com.example.viewmodel.JarvisUiState

private val quickCommands = listOf(
    "Activate movie night",
    "Dim living room lights to 30%",
    "Run full system diagnostic",
    "Launch Aegis defense game"
)

@Composable
fun CoreScreen(
    uiState: JarvisUiState,
    onCoreVoiceTap: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onRetryCommand: () -> Unit,
    onToggleAutoListen: (Boolean) -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissVoiceHint: () -> Unit,
    onOpenGameQuick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.chatFeed.size) {
        if (uiState.chatFeed.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatFeed.lastIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_holo_backdrop_1797179865488),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.28f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.4f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 680.dp
            val coreDiameter = if (maxHeight < 640.dp) 180.dp else if (isWide) 240.dp else 216.dp

            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Tactical HUD Header
                HudTelemetryHeader(
                    statusBanner = uiState.hudStatusBanner,
                    activeCount = uiState.activeDeviceCount,
                    totalCount = uiState.devices.size,
                    indoorTemp = uiState.indoorTemp,
                    totalWatts = uiState.totalWatts,
                    autoListenEnabled = uiState.autoListenEnabled,
                    onToggleAutoListen = onToggleAutoListen
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Holographic Orb Centerpiece
                HolographicCoreCanvas(
                    coreState = uiState.coreState,
                    voiceRms = uiState.voiceRms,
                    onCoreTap = onCoreVoiceTap,
                    coreSize = coreDiameter
                )

                // Voice / Core State Readout
                val liveReadout = when {
                    uiState.isListening && uiState.partialTranscript.isNotBlank() ->
                        "\"${uiState.partialTranscript}\""
                    uiState.isListening -> stringResource(R.string.core_listening_hint)
                    uiState.aiState is AiResponseState.Processing -> stringResource(R.string.core_thinking_hint)
                    uiState.isSpeaking -> stringResource(R.string.core_speaking_hint)
                    else -> stringResource(R.string.core_idle_hint)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = liveReadout,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (uiState.coreState) {
                            CoreVisualState.LISTENING -> MaterialTheme.colorScheme.secondary
                            CoreVisualState.THINKING -> TacticalAmber
                            CoreVisualState.SPEAKING -> EmeraldOnline
                            CoreVisualState.ALERT -> AlertCrimson
                            CoreVisualState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (uiState.isSpeaking) {
                        Spacer(modifier = Modifier.width(8.dp))
                        AssistChip(
                            onClick = onStopSpeaking,
                            label = { Text("Mute", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.VolumeOff,
                                    contentDescription = "Stop speaking",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("stop_speaking_button")
                        )
                    }
                }

                // Voice Hint Banner (if recognition unavailable or timed out)
                AnimatedVisibility(visible = uiState.voiceHint != null) {
                    uiState.voiceHint?.let { hint ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissVoiceHint) {
                                    Text("OK")
                                }
                            }
                        }
                    }
                }

                // Explicit AI Error Card (Transparent propagation)
                AnimatedVisibility(visible = uiState.aiState is AiResponseState.Error) {
                    val errorMsg = (uiState.aiState as? AiResponseState.Error)?.message.orEmpty()
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                        ),
                        border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("ai_error_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Error",
                                tint = AlertCrimson
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRetryCommand,
                                modifier = Modifier.testTag("retry_ai_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Retry",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }

                // Quick Voice/Action Chips + Game Shortcut
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        AssistChip(
                            onClick = onOpenGameQuick,
                            label = { Text("Aegis Game", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.SportsEsports,
                                    contentDescription = null,
                                    tint = TacticalAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                            ),
                            border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("quick_launch_game_chip")
                        )
                    }
                    items(quickCommands) { cmd ->
                        AssistChip(
                            onClick = { onSubmitCommand(cmd) },
                            label = { Text(cmd, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        )
                    }
                }

                // Comms Feed
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("comms_feed")
                ) {
                    items(uiState.chatFeed, key = { it.id }) { entry ->
                        CommsMessageCard(entry = entry)
                    }
                }

                // Bottom Voice & Text Command Dock
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                stringResource(R.string.command_input_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArcCyan,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSubmitCommand(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_text_input")
                    )

                    FilledIconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSubmitCommand(inputText)
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank() && uiState.aiState !is AiResponseState.Processing,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command"
                        )
                    }

                    FilledIconButton(
                        onClick = onCoreVoiceTap,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (uiState.isListening) AlertCrimson else ArcCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(52.dp)
                            .testTag("mic_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = if (uiState.isListening) "Stop listening" else "Activate voice command"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudTelemetryHeader(
    statusBanner: String,
    activeCount: Int,
    totalCount: Int,
    indoorTemp: Int,
    totalWatts: Int,
    autoListenEnabled: Boolean,
    onToggleAutoListen: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(ArcCyan, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilterChip(
                    selected = autoListenEnabled,
                    onClick = { onToggleAutoListen(!autoListenEnabled) },
                    label = {
                        Text(
                            text = if (autoListenEnabled) "Hands-Free ON" else "Hands-Free",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Hearing,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = ArcCyan,
                        selectedLeadingIconColor = ArcCyan
                    ),
                    modifier = Modifier.testTag("hands_free_toggle_chip")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryPill(
                    icon = Icons.Filled.Bolt,
                    label = "${totalWatts}W · $activeCount/$totalCount Nodes"
                )
                TelemetryPill(
                    icon = Icons.Filled.Thermostat,
                    label = "${indoorTemp}°F"
                )
            }
        }
    }
}

@Composable
private fun TelemetryPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CommsMessageCard(entry: ChatEntry) {
    val isUser = entry.isUser
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                }
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) ArcCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
            ),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isUser) "COMMANDER" else (entry.hudBadge ?: "JARVIS CORE"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.secondary else ArcCyan
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = entry.timestampLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
