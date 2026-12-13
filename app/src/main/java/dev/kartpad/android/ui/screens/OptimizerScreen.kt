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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.kartpad.android.data.AspectRatioMode
import dev.kartpad.android.data.BenchmarkRecord
import dev.kartpad.android.data.GraphicsEngine
import dev.kartpad.android.data.HudSize
import dev.kartpad.android.data.KartPadConfig
import dev.kartpad.android.data.RenderScaleOption
import dev.kartpad.android.data.SpeedPreset
import dev.kartpad.android.engine.DeviceHardwareProfile
import dev.kartpad.android.engine.DeviceOptimizer
import dev.kartpad.android.engine.TelemetrySnapshot
import dev.kartpad.android.ui.BenchmarkUiState
import dev.kartpad.android.ui.components.PacingPill
import dev.kartpad.android.ui.components.SectionHeader
import dev.kartpad.android.ui.components.TelemetrySparkline
import dev.kartpad.android.ui.components.ToggleRowCard
import dev.kartpad.android.ui.theme.LocalTelemetryColors
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptimizerScreen(
    config: KartPadConfig,
    hardware: DeviceHardwareProfile,
    telemetry: TelemetrySnapshot,
    benchmarkState: BenchmarkUiState,
    benchmarks: List<BenchmarkRecord>,
    onUpdateConfig: ((KartPadConfig) -> KartPadConfig) -> Unit,
    onApplySpeedPreset: (SpeedPreset) -> Unit,
    onRunBenchmark: () -> Unit,
    onCopyDiagnostics: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "FRAME PACING & TUNER",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Decoupled internal GX scale, ADPF big-core boost & 1% low stability",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Live Hardware Telemetry Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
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
                            Text(
                                text = "Live Pipeline Target",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            PacingPill(
                                label = "Thermal: ${hardware.thermalStatusLabel}",
                                color = if (hardware.thermalStatusLabel == "Nominal") telemetryColors.good else telemetryColors.warn,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            MetricBox(
                                label = "INTERNAL GX",
                                value = "${internalW}×${internalH}",
                                modifier = Modifier.weight(1f),
                            )
                            MetricBox(
                                label = "NATIVE PANEL",
                                value = "${hardware.physicalWidthPx}×${hardware.physicalHeightPx}",
                                modifier = Modifier.weight(1f),
                            )
                            MetricBox(
                                label = "TARGET",
                                value = "${config.targetFps} FPS",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (telemetry.recentFrameTimesMs.isNotEmpty()) {
                            TelemetrySparkline(
                                frameTimesMs = telemetry.recentFrameTimesMs,
                                targetFps = config.targetFps,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                            )
                            Text(
                                text = "Last session: ${telemetry.currentFps.roundToInt()} FPS avg · ${telemetry.onePercentLowFps.roundToInt()} FPS 1% low · P95 ${"%.1f".format(telemetry.p95FrameMs)}ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = telemetryColors.good,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRunBenchmark,
                                enabled = !benchmarkState.running,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("run_benchmark_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (benchmarkState.running) {
                                        "Benchmarking (${benchmarkState.secondsRemaining}s)…"
                                    } else {
                                        "Run 10s Pacing Test"
                                    },
                                )
                            }
                            OutlinedButton(
                                onClick = onCopyDiagnostics,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_diagnostics_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Diagnostics", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Log")
                            }
                        }
                    }
                }
            }

            // Speed Presets
            item {
                SectionHeader(title = "Speed Preset")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpeedPreset.entries.filter { it != SpeedPreset.CUSTOM }.forEach { preset ->
                        FilterChip(
                            selected = config.speedPreset == preset,
                            onClick = { onApplySpeedPreset(preset) },
                            enabled = preset != SpeedPreset.ULTRA_120 || hardware.maxRefreshHz >= 119f,
                            label = { Text(preset.label) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("speed_preset_${preset.name.lowercase()}"),
                        )
                    }
                }
            }

            // Graphics Engine & Target FPS
            item {
                SectionHeader(title = "GX Engine & Refresh Cadence")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GraphicsEngine.entries.forEach { engine ->
                        FilterChip(
                            selected = config.graphicsEngine == engine,
                            onClick = { onUpdateConfig { it.copy(graphicsEngine = engine) } },
                            label = { Text(engine.label) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("engine_${engine.id}"),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(30, 60, 120).forEach { fps ->
                        FilterChip(
                            selected = config.targetFps == fps,
                            onClick = { onUpdateConfig { it.copy(targetFps = fps) } },
                            enabled = fps != 120 || hardware.maxRefreshHz >= 119f,
                            label = { Text("$fps FPS") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("target_fps_$fps"),
                        )
                    }
                }
            }

            // Internal Render Resolution (Crucial fix for 2800x1752 Honor Pad V9)
            item {
                SectionHeader(
                    title = "Internal Render Resolution",
                    subtitle = "Decoupled from ${hardware.physicalWidthPx}×${hardware.physicalHeightPx} panel so Mali/Adreno never stalls on 2.8K fill-rate",
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RenderScaleOption.entries.forEach { option ->
                        FilterChip(
                            selected = abs(config.renderScale - option.scale) < 0.05f,
                            onClick = { onUpdateConfig { it.copy(renderScale = option.scale) } },
                            label = { Text(option.label) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("render_scale_${option.scale}"),
                        )
                    }
                }
            }

            // ADPF & Android 16 / MagicOS 10 Frame Pacing Toggles
            item { SectionHeader(title = "Android ADPF & Zero-Stutter Pipeline") }
            item {
                ToggleRowCard(
                    title = "ADPF Performance Hint Session",
                    description = "Reports exact frame work duration to Dimensity big-core scheduler to kill 1% low drops",
                    checked = config.adpfPerformanceHints,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(adpfPerformanceHints = v) } },
                    testTag = "toggle_adpf",
                    icon = Icons.Rounded.Memory,
                )
            }
            item {
                ToggleRowCard(
                    title = "Unbuffered Touch & Gamepad Dispatch",
                    description = "Bypasses VSync input batching for near-0ms steering and drift hops",
                    checked = config.unbufferedInput,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(unbufferedInput = v) } },
                    testTag = "toggle_unbuffered_input",
                    icon = Icons.Rounded.TouchApp,
                )
            }
            item {
                ToggleRowCard(
                    title = "Lock Display Refresh Rate (60/120Hz)",
                    description = "Prevents 144Hz VRR/LTPO cadence mismatch or touch-idle clock drops",
                    checked = config.matchDisplayRefresh,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(matchDisplayRefresh = v) } },
                    testTag = "toggle_refresh_lock",
                    icon = Icons.Rounded.DisplaySettings,
                )
            }
            item {
                ToggleRowCard(
                    title = "Sustained Performance Mode",
                    description = "Stabilizes GPU/CPU thermals across 4-race Grand Prix cups without throttling spikes",
                    checked = config.sustainedPerformance,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(sustainedPerformance = v) } },
                    testTag = "toggle_sustained_perf",
                    icon = Icons.Rounded.Speed,
                )
            }
            item {
                ToggleRowCard(
                    title = "Thermal Headroom Auto-Scaler",
                    description = "Smoothly trims internal resolution if chassis warms past nominal thermal threshold",
                    checked = config.thermalAutoScale,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(thermalAutoScale = v) } },
                    testTag = "toggle_thermal_scaler",
                    icon = Icons.Rounded.Thermostat,
                )
            }
            item {
                ToggleRowCard(
                    title = "Skip Unready Shader Pipelines",
                    description = "Async fallback skips mid-race pipeline compilation hitches",
                    checked = config.skipUnreadyPipelines,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(skipUnreadyPipelines = v) } },
                    testTag = "toggle_skip_unready",
                    icon = Icons.Rounded.Bolt,
                )
            }
            item {
                ToggleRowCard(
                    title = "Precompile Shaders on Launch",
                    description = "Warms GX & EFB pipeline permutations before countdown begins",
                    checked = config.precompileShadersAtLaunch,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(precompileShadersAtLaunch = v) } },
                    testTag = "toggle_precompile",
                    icon = Icons.Rounded.AutoGraph,
                )
            }
            item {
                ToggleRowCard(
                    title = "Simpler Computer Karts",
                    description = "Reduces rival kart vertex/shadow load for locked 60 & 120 FPS in packed starts",
                    checked = config.simplerComputerKarts,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(simplerComputerKarts = v) } },
                    testTag = "toggle_simpler_karts",
                )
            }
            item {
                ToggleRowCard(
                    title = "Disable Wii Copy Filter (Crisper Image)",
                    description = "Removes 480i deflicker blur and cuts EFB resolve bandwidth",
                    checked = config.disableCopyFilter,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(disableCopyFilter = v) } },
                    testTag = "toggle_copy_filter",
                )
            }
            item {
                ToggleRowCard(
                    title = "Disable Bloom Pass",
                    description = "Reduces overdraw on Mali-G615 for maximum 120 FPS headroom",
                    checked = config.disableBloom,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(disableBloom = v) } },
                    testTag = "toggle_disable_bloom",
                )
            }

            // Aspect Ratio & HUD Sizing
            item {
                SectionHeader(title = "Aspect Ratio & Telemetry HUD")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatioMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.aspectMode == mode,
                            onClick = { onUpdateConfig { it.copy(aspectMode = mode) } },
                            label = { Text(mode.label) },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudSize.entries.forEach { sz ->
                        FilterChip(
                            selected = config.hudSize == sz,
                            onClick = { onUpdateConfig { it.copy(hudSize = sz) } },
                            label = { Text("HUD: ${sz.label}") },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
            }

            if (benchmarks.isNotEmpty()) {
                item { SectionHeader(title = "Saved Pacing Benchmarks") }
                items(benchmarks.take(5), key = { it.id }) { rec ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetryColors.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${rec.profileLabel} · ${rec.renderScale}× (${rec.targetFps} FPS)",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "P95 ${"%.1f".format(rec.p95FrameMs)}ms · Max stutter ${"%.1f".format(rec.maxStutterMs)}ms · ${rec.thermalStatus}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PacingPill(
                                label = "${rec.avgFps.roundToInt()} / 1% ${rec.onePercentLowFps.roundToInt()}",
                                color = if (rec.onePercentLowFps >= rec.targetFps * 0.85f) telemetryColors.good else telemetryColors.warn,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
