package dev.kartpad.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import dev.kartpad.android.R
import dev.kartpad.android.data.GameProfile
import dev.kartpad.android.data.GraphicsEngine
import dev.kartpad.android.data.KartPadConfig
import dev.kartpad.android.data.LaunchPreference
import dev.kartpad.android.engine.DeviceHardwareProfile
import dev.kartpad.android.engine.DeviceOptimizer
import dev.kartpad.android.ui.components.PacingPill
import dev.kartpad.android.ui.components.SectionHeader
import dev.kartpad.android.ui.theme.LocalTelemetryColors
import dev.kartpad.android.updater.RetroRewindAutoUpdateWorker
import kotlin.math.roundToInt

@Composable
fun LauncherScreen(
    config: KartPadConfig,
    hardware: DeviceHardwareProfile,
    retroCheckState: String,
    retroWorkInfo: WorkInfo?,
    onLaunchProfile: (GameProfile) -> Unit,
    onApplyTabletOptimization: (Int) -> Unit,
    onCheckRetroUpdate: () -> Unit,
    onCancelRetroUpdate: () -> Unit,
    onChangeLaunchPref: (LaunchPreference) -> Unit,
    onToggleTheme: () -> Unit,
    onNavigateOptimizer: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val (internalW, internalH) = DeviceOptimizer.internalFramebufferSize(config)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "KARTPAD GARAGE",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${hardware.deviceTitle} · ${hardware.socLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (config.darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Light or Dark Theme",
                        )
                    }
                }
            }

            // Hero Pit-Wall Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_circuit_1797182241679),
                            contentDescription = "KartPad Night Racing Circuit",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x220E1117),
                                            Color(0xDC0E1117),
                                        ),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PacingPill(
                                    label = if (config.graphicsEngine == GraphicsEngine.WIICOMPILED) {
                                        "WIICOMPILED 0.9 OFF-THREAD GX"
                                    } else {
                                        "CLASSIC SYNC GX"
                                    },
                                    color = telemetryColors.cyan,
                                )
                                PacingPill(
                                    label = "${config.targetFps} FPS · ${internalW}×${internalH}",
                                    color = telemetryColors.good,
                                )
                            }
                            Text(
                                text = "Zero-Stutter Native Frame Pacing",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Hardware / Dimensity / Honor Pad V9 One-Tap Optimizer Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cyan.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Memory,
                                    contentDescription = "SoC Optimizer",
                                    tint = telemetryColors.cyan,
                                )
                                Text(
                                    text = "SoC & Panel Optimizer",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            PacingPill(
                                label = "${hardware.physicalWidthPx}×${hardware.physicalHeightPx} @ ${hardware.maxRefreshHz.roundToInt()}Hz",
                                color = telemetryColors.cyan,
                            )
                        }
                        Text(
                            text = hardware.optimizationSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { onApplyTabletOptimization(60) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("optimize_60_button"),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Lock 60 FPS")
                            }
                            FilledTonalButton(
                                onClick = { onApplyTabletOptimization(120) },
                                enabled = hardware.maxRefreshHz >= 119f,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("optimize_120_button"),
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("120 FPS Pro")
                            }
                            OutlinedButton(
                                onClick = onNavigateOptimizer,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_tuner_button"),
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Open Full Frame Pacing Tuner")
                            }
                        }
                    }
                }
            }

            // Retro Rewind Live Auto-Updater Card
            item {
                val isUpdating = retroWorkInfo != null &&
                    (retroWorkInfo.state == WorkInfo.State.RUNNING || retroWorkInfo.state == WorkInfo.State.ENQUEUED)
                val progressPct = retroWorkInfo?.progress?.getInt(RetroRewindAutoUpdateWorker.KEY_PROGRESS_PCT, 0) ?: 0
                val phaseLabel = retroWorkInfo?.progress?.getString(RetroRewindAutoUpdateWorker.KEY_PHASE)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (config.retroUpdateAvailable) telemetryColors.warn else telemetryColors.cardBorder,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (config.retroUpdateAvailable) Icons.Rounded.CloudDownload else Icons.Rounded.CloudDone,
                                    contentDescription = "Retro Rewind Auto-Updater",
                                    tint = if (config.retroUpdateAvailable) telemetryColors.warn else telemetryColors.good,
                                )
                                Column {
                                    Text(
                                        text = "Retro Rewind Auto-Updater",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "Installed v${config.retroInstalledVersion} · Remote v${config.retroLatestKnownVersion}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            PacingPill(
                                label = if (config.retroAutoUpdateEnabled) "AUTO ON" else "MANUAL",
                                color = if (config.retroAutoUpdateEnabled) telemetryColors.good else telemetryColors.warn,
                            )
                        }
                        Text(
                            text = if (isUpdating) {
                                "Syncing pack (${phaseLabel ?: "queued"} · $progressPct%)…"
                            } else {
                                retroCheckState
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isUpdating) {
                            LinearProgressIndicator(
                                progress = { (progressPct / 100f).coerceIn(0.08f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(MaterialTheme.shapes.small),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilledTonalButton(
                                onClick = onCheckRetroUpdate,
                                enabled = !isUpdating,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("check_retro_update_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Check & Auto-Update")
                            }
                            if (isUpdating) {
                                OutlinedButton(
                                    onClick = onCancelRetroUpdate,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("cancel_retro_update_button"),
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            // Launch Game Cards
            item {
                SectionHeader(
                    title = "Launch Track Mode",
                    subtitle = if (config.gameDataImported) {
                        "Game source: ${config.gameDataLabel} (${config.gameDataFileCount} entries)"
                    } else {
                        "Built-in telemetry circuit ready · Import RMCP01 folder anytime in Data & RR"
                    },
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LaunchGameCard(
                        profile = GameProfile.BASE,
                        accent = MaterialTheme.colorScheme.primary,
                        badge = "${config.targetFps} FPS READY",
                        testTag = "launch_base_button",
                        onClick = { onLaunchProfile(GameProfile.BASE) },
                    )
                    LaunchGameCard(
                        profile = GameProfile.RETRO_REWIND,
                        accent = MaterialTheme.colorScheme.secondary,
                        badge = "v${config.retroInstalledVersion} ONLINE",
                        testTag = "launch_retro_button",
                        onClick = { onLaunchProfile(GameProfile.RETRO_REWIND) },
                    )
                }
            }

            // On-launch preference selector
            item {
                SectionHeader(title = "On Launch Behavior")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LaunchPreference.entries.forEach { pref ->
                        FilterChip(
                            selected = config.launchPreference == pref,
                            onClick = { onChangeLaunchPref(pref) },
                            label = { Text(pref.label) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("launch_pref_${pref.id}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchGameCard(
    profile: GameProfile,
    accent: Color,
    badge: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (profile == GameProfile.RETRO_REWIND) Icons.Rounded.AutoAwesome else Icons.Rounded.Flag,
                    contentDescription = profile.title,
                    tint = accent,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = profile.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                PacingPill(label = badge, color = accent)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play ${profile.title}")
                Spacer(Modifier.width(4.dp))
                Text("Play")
            }
        }
    }
}
