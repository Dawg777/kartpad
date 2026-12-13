package dev.kartpad.android.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import dev.kartpad.android.data.KartPadConfig
import dev.kartpad.android.engine.ConnectedControllerInfo
import dev.kartpad.android.ui.components.ActionRowCard
import dev.kartpad.android.ui.components.PacingPill
import dev.kartpad.android.ui.components.SectionHeader
import dev.kartpad.android.ui.components.ToggleRowCard
import dev.kartpad.android.ui.theme.LocalTelemetryColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsScreen(
    config: KartPadConfig,
    controllers: List<ConnectedControllerInfo>,
    motionSteer: Float,
    onUpdateConfig: ((KartPadConfig) -> KartPadConfig) -> Unit,
    onResetTouchLayout: () -> Unit,
    onTestRumble: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    var editingButtonKey by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "CONTROLS & AUDIO",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Near-0ms touch controls, gyroscope tilt steering, gamepads, rumble & audio mix",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Touch Controls
            item { SectionHeader(title = "Touch Overlay & Ergonomics") }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Overlay Opacity: ${(config.touchOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Slider(
                            value = config.touchOpacity,
                            onValueChange = { v -> onUpdateConfig { it.copy(touchOpacity = v) } },
                            valueRange = 0.25f..1.0f,
                            modifier = Modifier.testTag("slider_touch_opacity"),
                        )
                        Text(
                            text = "Global Button Scale: ${(config.touchScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Slider(
                            value = config.touchScale,
                            onValueChange = { v -> onUpdateConfig { it.copy(touchScale = v) } },
                            valueRange = 0.7f..1.4f,
                            modifier = Modifier.testTag("slider_touch_scale"),
                        )
                        OutlinedButton(
                            onClick = onResetTouchLayout,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reset_touch_layout_button"),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Touch Positions")
                        }
                    }
                }
            }
            item {
                ToggleRowCard(
                    title = "Auto-Accelerate Latch (1s Hold)",
                    description = "Hold A for 1 second to lock gas pedal without holding your thumb down",
                    checked = config.touchAutoAccelerate,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(touchAutoAccelerate = v) } },
                    testTag = "toggle_auto_accel",
                    icon = Icons.Rounded.AutoMode,
                )
            }
            item {
                ToggleRowCard(
                    title = "Hold L for Item Trailing",
                    description = "Tap-hold L (0.67s) to keep shells & bananas trailing cleanly behind your kart",
                    checked = config.touchItemHold,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(touchItemHold = v) } },
                    testTag = "toggle_item_hold",
                    icon = Icons.Rounded.TouchApp,
                )
            }
            item {
                ToggleRowCard(
                    title = "Hide Touch Overlay with Gamepad",
                    description = "Automatically hides touch buttons when a physical controller is active",
                    checked = config.hideTouchOnController,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(hideTouchOnController = v) } },
                    testTag = "toggle_hide_touch_gamepad",
                    icon = Icons.Rounded.SportsEsports,
                )
            }

            // Motion Steering & Shake to Trick
            item { SectionHeader(title = "Motion Steering & Trick Sensor") }
            item {
                ToggleRowCard(
                    title = "Accelerometer Tilt Steering",
                    description = "Steer by tilting your Honor Pad V9 or phone smoothly",
                    checked = config.motionSteeringEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(motionSteeringEnabled = v) } },
                    testTag = "toggle_motion_steer",
                    icon = Icons.Rounded.ScreenRotation,
                )
            }
            if (config.motionSteeringEnabled) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetryColors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Live Tilt Telemetry: ${"%.2f".format(motionSteer)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = telemetryColors.cyan,
                            )
                            LinearProgressIndicator(
                                progress = { ((motionSteer + 1f) / 2f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                            )
                            Text(
                                text = "Steering Sensitivity: ${"%.2f".format(config.motionSteeringSensitivity)}×",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Slider(
                                value = config.motionSteeringSensitivity,
                                onValueChange = { v -> onUpdateConfig { it.copy(motionSteeringSensitivity = v) } },
                                valueRange = 0.5f..2.0f,
                            )
                        }
                    }
                }
            }
            item {
                ToggleRowCard(
                    title = "Shake to Wheelie / Ramp Trick",
                    description = "Quick upward flick executes stunts on ramps and bike wheelies",
                    checked = config.shakeToTrick,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(shakeToTrick = v) } },
                    testTag = "toggle_shake_trick",
                    icon = Icons.Rounded.Vibration,
                )
            }

            // Connected Physical Controllers & Rumble
            item { SectionHeader(title = "Physical Controllers & Rumble") }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Games, contentDescription = null, tint = telemetryColors.cyan)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (controllers.isEmpty()) {
                                        "No Bluetooth/USB controller connected"
                                    } else {
                                        "${controllers.size} controller(s) active"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            PacingPill(
                                label = if (controllers.isEmpty()) "TOUCH P1" else "GAMEPAD P1",
                                color = if (controllers.isEmpty()) telemetryColors.warn else telemetryColors.good,
                            )
                        }
                        controllers.forEach { dev ->
                            Text(
                                text = "• ${dev.name} (ID ${dev.id})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                ToggleRowCard(
                    title = "Haptic / Controller Rumble",
                    description = "Tactile feedback on boosts, drifts & hits",
                    checked = config.controllerRumble,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(controllerRumble = v) } },
                    testTag = "toggle_rumble",
                    icon = Icons.Rounded.Vibration,
                )
            }
            if (config.controllerRumble) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetryColors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Rumble Strength: ${config.controllerRumbleStrength}%", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = onTestRumble, modifier = Modifier.height(48.dp)) {
                                    Text("Pulse Test")
                                }
                            }
                            Slider(
                                value = config.controllerRumbleStrength.toFloat(),
                                onValueChange = { v -> onUpdateConfig { it.copy(controllerRumbleStrength = v.roundToInt()) } },
                                valueRange = 20f..200f,
                            )
                        }
                    }
                }
            }

            // Button Mappings
            item { SectionHeader(title = "Button Mapping") }
            config.buttonMappings.forEach { (action, binding) ->
                item(key = action) {
                    ActionRowCard(
                        title = action,
                        subtitle = "Bound to $binding",
                        icon = Icons.Rounded.SportsEsports,
                        trailingBadge = "REMAP",
                        onClick = { editingButtonKey = action },
                        testTag = "remap_${action.take(6)}",
                    )
                }
            }

            // Audio Mixer
            item { SectionHeader(title = "Audio Mixer") }
            item {
                ToggleRowCard(
                    title = "Custom Music & SFX Balance",
                    description = "Override Wii DSP audio volumes independently",
                    checked = config.customAudioMix,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(customAudioMix = v) } },
                    testTag = "toggle_audio_mix",
                    icon = Icons.Rounded.VolumeUp,
                )
            }
            if (config.customAudioMix) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetryColors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Music Volume: ${config.musicVolumePercent}%", style = MaterialTheme.typography.titleMedium)
                            Slider(
                                value = config.musicVolumePercent.toFloat(),
                                onValueChange = { v -> onUpdateConfig { it.copy(musicVolumePercent = v.roundToInt()) } },
                                valueRange = 0f..100f,
                            )
                            Text("SFX Volume: ${config.sfxVolumePercent}%", style = MaterialTheme.typography.titleMedium)
                            Slider(
                                value = config.sfxVolumePercent.toFloat(),
                                onValueChange = { v -> onUpdateConfig { it.copy(sfxVolumePercent = v.roundToInt()) } },
                                valueRange = 0f..100f,
                            )
                        }
                    }
                }
            }
        }
    }

    editingButtonKey?.let { key ->
        val choices = listOf(
            "South (A / Cross)",
            "East (B / Circle)",
            "West (X / Square)",
            "North (Y / Triangle)",
            "L1 / L2 Trigger",
            "R1 / R2 Trigger",
            "D-Pad Up",
            "Start / Options",
        )
        AlertDialog(
            onDismissRequest = { editingButtonKey = null },
            title = { Text("Bind $key") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    choices.forEach { option ->
                        FilterChip(
                            selected = config.buttonMappings[key] == option,
                            onClick = {
                                onUpdateConfig { cfg ->
                                    val nextMap = cfg.buttonMappings.toMutableMap()
                                    nextMap[key] = option
                                    cfg.copy(buttonMappings = nextMap)
                                }
                                editingButtonKey = null
                            },
                            label = { Text(option) },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingButtonKey = null }) { Text("Close") }
            },
        )
    }
}
