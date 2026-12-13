package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.LogSource
import com.example.data.TelemetryLogEntry
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.TacticalAmber
import com.example.viewmodel.JarvisUiState

@Composable
fun TelemetryScreen(
    uiState: JarvisUiState,
    onToggleAutoListen: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onRequestMicPermission: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("telemetry_screen_list")
        ) {
            item {
                Text(
                    text = "SYSTEM & VOICE TELEMETRY",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Hands-Free & Voice Preferences Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = ArcCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "HANDS-FREE VOICE PROTOCOL",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Mic permission row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = if (uiState.hasMicPermission) EmeraldOnline else TacticalAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Microphone Access",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = when {
                                            !uiState.isSpeechSupported -> "Speech recognizer service unavailable on device"
                                            uiState.hasMicPermission -> "Authorized for hands-free voice commands"
                                            else -> "Permission required for voice activation"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!uiState.hasMicPermission) {
                                Button(
                                    onClick = onRequestMicPermission,
                                    modifier = Modifier.testTag("grant_mic_button")
                                ) {
                                    Text("Authorize")
                                }
                            }
                        }

                        // Auto-Listen Loop
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Hearing,
                                    contentDescription = null,
                                    tint = ArcCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Continuous Hands-Free Loop",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "Automatically re-arm microphone after Jarvis speaks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.autoListenEnabled,
                                onCheckedChange = onToggleAutoListen,
                                colors = SwitchDefaults.colors(checkedTrackColor = ArcCyan),
                                modifier = Modifier.testTag("settings_auto_listen_switch")
                            )
                        }

                        // TTS Voice Output
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = EmeraldOnline,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Vocal Response Synthesis",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "Speak AI responses aloud via Text-to-Speech",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.ttsEnabled,
                                onCheckedChange = onToggleTts,
                                colors = SwitchDefaults.colors(checkedTrackColor = EmeraldOnline),
                                modifier = Modifier.testTag("settings_tts_switch")
                            )
                        }

                        // Speech Rate Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Voice Cadence",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${String.format("%.2f", uiState.speechRate)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ArcCyan
                                )
                            }
                            Slider(
                                value = uiState.speechRate,
                                onValueChange = onSpeechRateChange,
                                valueRange = 0.8f..1.4f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ArcCyan,
                                    activeTrackColor = ArcCyan
                                ),
                                modifier = Modifier.testTag("speech_rate_slider")
                            )
                        }
                    }
                }
            }

            // Core Diagnostics Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Memory,
                                contentDescription = null,
                                tint = TacticalAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "NEURAL & SIMULATION METRICS",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        DiagnosticRow("AI Engine", "Firebase AI Logic · Gemini 4 Hydrogen")
                        DiagnosticRow("Failover Engine", "Gemini 3.5 Flash-Lite (Auto)")
                        DiagnosticRow("Smart Home Bridge", "${uiState.activeDeviceCount}/${uiState.devices.size} Active · ${uiState.totalWatts}W")
                        DiagnosticRow("Aegis High Score", "${uiState.gameHighScore} pts (Wave ${uiState.gameBestWave})")
                    }
                }
            }

            // Activity Log Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CHRONOLOGICAL EVENT LOG",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (uiState.telemetryLogs.isNotEmpty()) {
                        TextButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
            }

            if (uiState.telemetryLogs.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No telemetry events recorded yet. Issue a voice command or toggle a smart home node.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.telemetryLogs, key = { it.id }) { log ->
                    TelemetryLogCard(log)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TelemetryLogCard(entry: TelemetryLogEntry) {
    val badgeColor = when {
        entry.isAlert -> AlertCrimson
        entry.source == LogSource.AI -> ArcCyan
        entry.source == LogSource.VOICE -> EmeraldOnline
        entry.source == LogSource.GAME -> TacticalAmber
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (entry.isAlert) AlertCrimson.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = badgeColor.copy(alpha = 0.16f),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    text = entry.source.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = entry.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
