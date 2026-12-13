package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Blinds
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DeviceCategory
import com.example.data.HomeScene
import com.example.data.RoomType
import com.example.data.SmartDevice
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.TacticalAmber
import com.example.viewmodel.JarvisUiState
import kotlin.math.roundToInt

@Composable
fun SmartHomeScreen(
    uiState: JarvisUiState,
    onSelectRoom: (RoomType) -> Unit,
    onActivateScene: (String) -> Unit,
    onToggleDevice: (String) -> Unit,
    onSetDeviceLevel: (String, Int) -> Unit,
    onCycleClimateMode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val columns = if (maxWidth >= 680.dp) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
                .testTag("smart_home_grid")
        ) {
            item(span = { GridItemSpan(columns) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "SMART HOME MATRIX",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${uiState.activeDeviceCount} of ${uiState.devices.size} nodes active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (uiState.perimeterSecured) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (uiState.perimeterSecured) EmeraldOnline.copy(alpha = 0.6f) else AlertCrimson
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = if (uiState.perimeterSecured) EmeraldOnline else AlertCrimson,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.perimeterSecured) "ARMED" else "CHECK LOCKS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.perimeterSecured) EmeraldOnline else AlertCrimson
                                )
                            }
                        }
                    }

                    // Telemetry Summary Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryMetricCard(
                            label = "POWER LOAD",
                            value = "${uiState.totalWatts} W",
                            accentColor = ArcCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMetricCard(
                            label = "CLIMATE",
                            value = "${uiState.indoorTemp}°F",
                            accentColor = TacticalAmber,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMetricCard(
                            label = "SCENE",
                            value = uiState.scenes.firstOrNull { it.id == uiState.activeSceneId }?.name ?: "Custom",
                            accentColor = EmeraldOnline,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Scene Protocols
                    Text(
                        text = "SCENE PROTOCOLS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(uiState.scenes, key = { it.id }) { scene ->
                            SceneProtocolCard(
                                scene = scene,
                                isActive = uiState.activeSceneId == scene.id,
                                onClick = { onActivateScene(scene.id) }
                            )
                        }
                    }

                    // Room Filter Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(RoomType.entries) { room ->
                            FilterChip(
                                selected = uiState.selectedRoom == room,
                                onClick = { onSelectRoom(room) },
                                label = {
                                    Text(
                                        text = room.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = ArcCyan
                                ),
                                modifier = Modifier.testTag("room_filter_${room.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            items(uiState.filteredDevices, key = { it.id }) { device ->
                SmartDeviceCard(
                    device = device,
                    onToggle = { onToggleDevice(device.id) },
                    onLevelChange = { onSetDeviceLevel(device.id, it) },
                    onCycleClimateMode = { onCycleClimateMode(device.id) }
                )
            }
        }
    }
}

@Composable
private fun TelemetryMetricCard(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SceneProtocolCard(
    scene: HomeScene,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val icon = when (scene.id) {
        "morning_wake" -> Icons.Filled.WbSunny
        "focus_lab" -> Icons.Filled.Science
        "movie_night" -> Icons.Filled.Theaters
        else -> Icons.Filled.NightlightRound
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) ArcCyan else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .width(176.dp)
            .testTag("scene_card_${scene.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) ArcCyan else TacticalAmber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = scene.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = scene.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmartDeviceCard(
    device: SmartDevice,
    onToggle: () -> Unit,
    onLevelChange: (Int) -> Unit,
    onCycleClimateMode: () -> Unit
) {
    val icon = when (device.category) {
        DeviceCategory.LIGHT -> Icons.Filled.Lightbulb
        DeviceCategory.CLIMATE -> Icons.Filled.Thermostat
        DeviceCategory.SECURITY -> if (device.isOn) Icons.Filled.Lock else Icons.Filled.LockOpen
        DeviceCategory.AUDIO -> Icons.Filled.Speaker
        DeviceCategory.SHADES -> Icons.Filled.Blinds
        DeviceCategory.PURIFIER -> Icons.Filled.Air
    }

    val accent = when {
        device.category == DeviceCategory.SECURITY && !device.isOn -> AlertCrimson
        device.isOn && device.category == DeviceCategory.CLIMATE -> TacticalAmber
        device.isOn -> ArcCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (device.isOn) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (device.isOn) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_card_${device.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = device.name,
                        tint = accent,
                        modifier = Modifier.padding(9.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${device.room.label} · ${device.modeLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (device.isOn) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${device.activeWatts}W",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }

                Switch(
                    checked = device.isOn,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = accent
                    ),
                    modifier = Modifier.testTag("device_switch_${device.id}")
                )
            }

            // Interactive Control Bar per Category
            when (device.category) {
                DeviceCategory.CLIMATE -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AssistChip(
                            onClick = onCycleClimateMode,
                            label = {
                                Text(
                                    text = device.modeLabel,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = { onLevelChange(device.level - 1) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("thermostat_minus")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease temperature")
                            }

                            Text(
                                text = "${device.level}${device.unit}",
                                style = MaterialTheme.typography.titleLarge,
                                color = TacticalAmber,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            FilledTonalIconButton(
                                onClick = { onLevelChange(device.level + 1) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .testTag("thermostat_plus")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase temperature")
                            }
                        }
                    }
                }

                DeviceCategory.LIGHT,
                DeviceCategory.AUDIO,
                DeviceCategory.SHADES,
                DeviceCategory.PURIFIER -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Slider(
                            value = device.level.toFloat(),
                            onValueChange = { onLevelChange(it.roundToInt()) },
                            valueRange = device.minLevel.toFloat()..device.maxLevel.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("device_slider_${device.id}")
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${device.level}${device.unit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                }

                DeviceCategory.SECURITY -> Unit
            }
        }
    }
}
