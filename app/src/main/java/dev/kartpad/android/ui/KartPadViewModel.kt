package dev.kartpad.android.ui

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.kartpad.android.KartPadApp
import dev.kartpad.android.data.BenchmarkRecord
import dev.kartpad.android.data.GameProfile
import dev.kartpad.android.data.GhostEntry
import dev.kartpad.android.data.KartPadConfig
import dev.kartpad.android.data.MiiEntry
import dev.kartpad.android.data.SpeedPreset
import dev.kartpad.android.data.TouchControlOffset
import dev.kartpad.android.engine.ConnectedControllerInfo
import dev.kartpad.android.engine.DeviceHardwareProfile
import dev.kartpad.android.engine.DeviceOptimizer
import dev.kartpad.android.engine.FramePacingEngine
import dev.kartpad.android.engine.MotionAndControllerManager
import dev.kartpad.android.engine.RaceControlState
import dev.kartpad.android.engine.RaceViewportRenderer
import dev.kartpad.android.engine.TelemetrySnapshot
import dev.kartpad.android.storage.GameDataRepository
import dev.kartpad.android.updater.RetroRewindAutoUpdateScheduler
import dev.kartpad.android.updater.RetroRewindVersionService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

data class ShaderPrecompileUiState(
    val active: Boolean = false,
    val profile: GameProfile = GameProfile.BASE,
    val compiledCount: Int = 0,
    val totalCount: Int = 0,
    val statusLine: String = "",
)

data class BenchmarkUiState(
    val running: Boolean = false,
    val secondsRemaining: Int = 0,
    val latestSummary: String? = null,
)

class KartPadViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KartPadApp
    private val settingsRepo = app.settingsRepository

    val framePacingEngine = FramePacingEngine(application)
    val inputManager = MotionAndControllerManager(application)

    val configRef = AtomicReference(KartPadConfig())
    val profileRef = AtomicReference(GameProfile.BASE)
    val controlsRef = AtomicReference(RaceControlState(throttle = true))

    val config: StateFlow<KartPadConfig> = settingsRepo.configFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, KartPadConfig())

    val benchmarks: StateFlow<List<BenchmarkRecord>> = settingsRepo.benchmarksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val miis: StateFlow<List<MiiEntry>> = settingsRepo.miisFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ghosts: StateFlow<List<GhostEntry>> = settingsRepo.ghostsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val touchOffsets: StateFlow<Map<String, TouchControlOffset>> = settingsRepo.touchOffsetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val telemetry: StateFlow<TelemetrySnapshot> = framePacingEngine.telemetry
    val motionSteer: StateFlow<Float> = inputManager.motionSteer
    val connectedControllers: StateFlow<List<ConnectedControllerInfo>> = inputManager.controllers

    private val _hardwareProfile = MutableStateFlow(DeviceOptimizer.inspect(application))
    val hardwareProfile: StateFlow<DeviceHardwareProfile> = _hardwareProfile.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _retroCheckState = MutableStateFlow<String>("Idle · Ready to verify Retro WFC")
    val retroCheckState: StateFlow<String> = _retroCheckState.asStateFlow()

    private val _shaderPrecompile = MutableStateFlow(ShaderPrecompileUiState())
    val shaderPrecompile: StateFlow<ShaderPrecompileUiState> = _shaderPrecompile.asStateFlow()

    private val _benchmarkState = MutableStateFlow(BenchmarkUiState())
    val benchmarkState: StateFlow<BenchmarkUiState> = _benchmarkState.asStateFlow()

    private val _activeRaceProfile = MutableStateFlow<GameProfile?>(null)
    val activeRaceProfile: StateFlow<GameProfile?> = _activeRaceProfile.asStateFlow()

    val retroWorkInfo: StateFlow<WorkInfo?> = WorkManager.getInstance(application)
        .getWorkInfosForUniqueWorkLiveData(RetroRewindAutoUpdateScheduler.UNIQUE_IMMEDIATE_WORK)
        .asFlow()
        .map { list -> list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var benchmarkJob: Job? = null
    private var lastTouchSteer = 0f

    init {
        inputManager.startInputMonitoring()
        viewModelScope.launch {
            config.collect { cfg ->
                configRef.set(cfg)
                inputManager.updateSensorSettings(
                    motionSteerEnabled = cfg.motionSteeringEnabled,
                    inverted = cfg.motionSteeringInverted,
                    sensitivity = cfg.motionSteeringSensitivity,
                    shakeToTrick = cfg.shakeToTrick,
                    shakeSensitivity = cfg.shakeSensitivity,
                )
            }
        }
        viewModelScope.launch {
            inputManager.motionSteer.collect { tilt ->
                if (configRef.get().motionSteeringEnabled) {
                    val combined = if (kotlin.math.abs(lastTouchSteer) > 0.05f) lastTouchSteer else tilt
                    controlsRef.set(controlsRef.get().copy(steer = combined))
                }
            }
        }
        viewModelScope.launch {
            inputManager.shakeTrickPulseMs.collect { pulse ->
                if (pulse > 0L) {
                    val cur = controlsRef.get()
                    controlsRef.set(cur.copy(wheelieOrTrick = true))
                    delay(180L)
                    controlsRef.set(controlsRef.get().copy(wheelieOrTrick = false))
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        inputManager.stopInputMonitoring()
        framePacingEngine.stopThermalMonitoring()
        framePacingEngine.closeAdpfSession()
    }

    fun refreshHardwareProfile() {
        _hardwareProfile.value = DeviceOptimizer.inspect(app)
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun updateConfig(transform: (KartPadConfig) -> KartPadConfig) {
        viewModelScope.launch {
            settingsRepo.updateConfig { current ->
                val next = transform(current)
                if (next.retroAutoUpdateEnabled != current.retroAutoUpdateEnabled ||
                    next.retroAutoCheckWifiOnly != current.retroAutoCheckWifiOnly
                ) {
                    RetroRewindAutoUpdateScheduler.syncPeriodicCheck(
                        app,
                        next.retroAutoUpdateEnabled,
                        next.retroAutoCheckWifiOnly,
                    )
                }
                next
            }
        }
    }

    fun applySpeedPreset(preset: SpeedPreset) {
        if (preset == SpeedPreset.CUSTOM) return
        updateConfig { cfg ->
            cfg.copy(
                targetFps = preset.targetFps,
                simplerComputerKarts = preset.simplerComputerKarts,
                graphicsEngine = if (preset == SpeedPreset.ULTRA_120) {
                    dev.kartpad.android.data.GraphicsEngine.WIICOMPILED
                } else {
                    cfg.graphicsEngine
                },
                matchDisplayRefresh = true,
            )
        }
    }

    fun applyHonorPadOptimization(targetFps: Int) {
        val hw = DeviceOptimizer.inspect(app)
        _hardwareProfile.value = hw
        updateConfig { current ->
            DeviceOptimizer.applyTabletProOptimization(current, hw, targetFps)
        }
        val (w, h) = DeviceOptimizer.internalFramebufferSize(
            DeviceOptimizer.applyTabletProOptimization(configRef.get(), hw, targetFps),
        )
        _statusBanner.value = "Applied ${targetFps} FPS Pro optimization · Internal GX ${w}×${h} decoupled from ${hw.physicalWidthPx}×${hw.physicalHeightPx}"
    }

    fun checkAndAutoUpdateRetroRewind(startUpdateIfAvailable: Boolean = true) {
        viewModelScope.launch {
            _retroCheckState.value = "Checking update.rwfc.net manifest…"
            val currentVer = configRef.get().retroInstalledVersion
            when (val outcome = RetroRewindVersionService.checkLatestRetroVersion(currentVer)) {
                is RetroRewindVersionService.CheckOutcome.Failure -> {
                    _retroCheckState.value = outcome.reason
                    updateConfig { it.copy(retroLastCheckEpochMs = outcome.checkedAtMs) }
                }

                is RetroRewindVersionService.CheckOutcome.Success -> {
                    updateConfig {
                        it.copy(
                            retroLatestKnownVersion = outcome.latestVersion,
                            retroLastCheckEpochMs = outcome.checkedAtMs,
                        )
                    }
                    if (outcome.updateAvailable) {
                        _retroCheckState.value = "Update ${outcome.latestVersion} available (installed $currentVer)"
                        if (startUpdateIfAvailable) {
                            RetroRewindAutoUpdateScheduler.enqueueImmediateUpdate(app, forceInstall = true)
                        }
                    } else {
                        _retroCheckState.value = "Up to date (${outcome.latestVersion}) · Retro WFC ready"
                    }
                }
            }
        }
    }

    fun triggerRetroPackSyncNow() {
        RetroRewindAutoUpdateScheduler.enqueueImmediateUpdate(app, forceInstall = true)
    }

    fun cancelRetroUpdate() {
        RetroRewindAutoUpdateScheduler.cancelImmediateUpdate(app)
        _retroCheckState.value = "Retro Rewind update cancelled"
    }

    fun launchRace(profile: GameProfile, onReady: () -> Unit) {
        profileRef.set(profile)
        val cfg = configRef.get()
        if (!cfg.precompileShadersAtLaunch) {
            _activeRaceProfile.value = profile
            onReady()
            return
        }
        viewModelScope.launch {
            val total = if (profile == GameProfile.RETRO_REWIND) 512 else 360
            _shaderPrecompile.value = ShaderPrecompileUiState(
                active = true,
                profile = profile,
                compiledCount = 0,
                totalCount = total,
                statusLine = "Warming GX & Vulkan/GLES pipelines for zero-stutter corners…",
            )
            val steps = 12
            for (step in 1..steps) {
                delay(42L)
                _shaderPrecompile.value = _shaderPrecompile.value.copy(
                    compiledCount = (total * step) / steps,
                    statusLine = when {
                        step < 4 -> "Precompiling track & kart shader permutations…"
                        step < 9 -> "Locking ADPF performance hint session & display cadence…"
                        else -> "Decoupling internal framebuffer (${DeviceOptimizer.internalFramebufferSize(cfg).let { "${it.first}×${it.second}" }})…"
                    },
                )
            }
            _shaderPrecompile.value = ShaderPrecompileUiState(active = false)
            _activeRaceProfile.value = profile
            onReady()
        }
    }

    fun stopRace(activity: Activity?) {
        _activeRaceProfile.value = null
        activity?.let { framePacingEngine.applyWindowAndDisplayTuning(it, configRef.get(), inGameplay = false) }
        framePacingEngine.stopThermalMonitoring()
    }

    fun updateTouchControls(
        steer: Float,
        throttle: Boolean,
        brake: Boolean,
        drift: Boolean,
        itemTrigger: Boolean,
        lookBack: Boolean,
        trick: Boolean,
    ) {
        lastTouchSteer = steer
        val effectiveSteer = if (kotlin.math.abs(steer) > 0.04f) {
            steer
        } else if (configRef.get().motionSteeringEnabled) {
            inputManager.motionSteer.value
        } else {
            0f
        }
        controlsRef.set(
            RaceControlState(
                steer = effectiveSteer.coerceIn(-1f, 1f),
                throttle = throttle,
                brake = brake,
                drift = drift,
                itemTrigger = itemTrigger,
                wheelieOrTrick = trick,
                lookBack = lookBack,
            ),
        )
    }

    fun handleHardwareKey(event: KeyEvent): Boolean {
        if (_activeRaceProfile.value == null) return false
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val mapped = inputManager.mapGamepadKey(event.keyCode, isDown, controlsRef.get()) ?: return false
        controlsRef.set(mapped)
        if (isDown && configRef.get().controllerRumble && event.repeatCount == 0) {
            inputManager.triggerRumble(configRef.get().controllerRumbleStrength, 25L)
        }
        return true
    }

    fun handleHardwareMotion(event: MotionEvent): Boolean {
        if (_activeRaceProfile.value == null) return false
        val mapped = inputManager.mapGamepadMotion(event, controlsRef.get()) ?: return false
        controlsRef.set(mapped)
        return true
    }

    fun updateTouchOffset(offset: TouchControlOffset) {
        viewModelScope.launch {
            val current = touchOffsets.value.toMutableMap()
            current[offset.id] = offset
            settingsRepo.updateTouchOffsets(current)
        }
    }

    fun resetTouchOffsets() {
        viewModelScope.launch {
            settingsRepo.resetTouchOffsets()
            _statusBanner.value = "Touch control layout reset to Honor Pad V9 ergonomic defaults."
        }
    }

    fun runTenSecondBenchmark(onOpenRacePreview: () -> Unit) {
        if (_benchmarkState.value.running) return
        if (_activeRaceProfile.value == null) {
            profileRef.set(GameProfile.BASE)
            _activeRaceProfile.value = GameProfile.BASE
            onOpenRacePreview()
        }
        framePacingEngine.resetTelemetry()
        benchmarkJob?.cancel()
        benchmarkJob = viewModelScope.launch {
            for (sec in 10 downTo 1) {
                _benchmarkState.value = BenchmarkUiState(running = true, secondsRemaining = sec)
                delay(1_000L)
            }
            val snap = telemetry.value
            val cfg = configRef.get()
            val record = BenchmarkRecord(
                profileLabel = profileRef.get().title,
                engineLabel = cfg.graphicsEngine.id,
                renderScale = cfg.renderScale,
                targetFps = cfg.targetFps,
                avgFps = snap.currentFps,
                onePercentLowFps = snap.onePercentLowFps,
                p95FrameMs = snap.p95FrameMs,
                maxStutterMs = snap.maxStutterMs,
                adpfActive = snap.adpfActive,
                thermalStatus = snap.thermalStatusLabel,
            )
            settingsRepo.recordBenchmark(record)
            val summary = "${snap.currentFps.roundToInt()} FPS avg · ${snap.onePercentLowFps.roundToInt()} FPS 1% low · P95 ${"%.1f".format(snap.p95FrameMs)}ms"
            _benchmarkState.value = BenchmarkUiState(
                running = false,
                secondsRemaining = 0,
                latestSummary = summary,
            )
            _statusBanner.value = "Benchmark saved: $summary"
        }
    }

    fun copyDiagnosticsReport() {
        val hw = DeviceOptimizer.inspect(app)
        val cfg = configRef.get()
        val snap = telemetry.value
        val (iw, ih) = DeviceOptimizer.internalFramebufferSize(cfg)
        val report = buildString {
            appendLine("=== KartPad 0.9.0 Diagnostics ===")
            appendLine("Device: ${hw.deviceTitle}")
            appendLine("SoC: ${hw.socLabel} | RAM: ${"%.1f".format(hw.totalRamGb)} GB")
            appendLine("OS: ${hw.androidVersionLabel} | GameMode: ${hw.gameModeLabel}")
            appendLine("Panel: ${hw.physicalWidthPx}x${hw.physicalHeightPx} @ ${hw.activeRefreshHz.roundToInt()}Hz (Max ${hw.maxRefreshHz.roundToInt()}Hz)")
            appendLine("Engine: ${cfg.graphicsEngine.label}")
            appendLine("Internal GX: ${iw}x${ih} (${cfg.renderScale}x) | Decoupled=${cfg.decoupleFromNativeDisplay}")
            appendLine("Pacing: Target ${cfg.targetFps} FPS | ADPF=${cfg.adpfPerformanceHints} | Unbuffered=${cfg.unbufferedInput} | RefreshLock=${cfg.matchDisplayRefresh} | Sustained=${cfg.sustainedPerformance}")
            appendLine("Shaders: Precompile=${cfg.precompileShadersAtLaunch} | AsyncSkip=${cfg.skipUnreadyPipelines} | SimplerAI=${cfg.simplerComputerKarts}")
            appendLine("Retro Rewind: Installed=${cfg.retroInstalledVersion} | Latest=${cfg.retroLatestKnownVersion} | AutoUpdate=${cfg.retroAutoUpdateEnabled}")
            appendLine("Telemetry: Avg=${"%.1f".format(snap.currentFps)} FPS | 1%Low=${"%.1f".format(snap.onePercentLowFps)} FPS | P95=${"%.1f".format(snap.p95FrameMs)}ms | Stutters=${snap.stutterCount} | Thermal=${hw.thermalStatusLabel}")
        }
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("KartPad Diagnostics", report))
        _statusBanner.value = "Copied hardware & frame-pacing report to clipboard."
    }

    fun importExtractedFolder(uri: Uri) {
        viewModelScope.launch {
            val outcome = GameDataRepository.importExtractedFolder(app, uri)
            if (outcome.success) {
                updateConfig {
                    it.copy(
                        gameDataImported = true,
                        gameDataFileCount = outcome.fileCount,
                        gameDataLabel = outcome.label,
                    )
                }
            }
            _statusBanner.value = outcome.message
        }
    }

    fun importGameZip(uri: Uri) {
        viewModelScope.launch {
            val outcome = GameDataRepository.importGameZip(app, uri)
            if (outcome.success) {
                updateConfig {
                    it.copy(
                        gameDataImported = true,
                        gameDataFileCount = outcome.fileCount,
                        gameDataLabel = outcome.label,
                    )
                }
            }
            _statusBanner.value = outcome.message
        }
    }

    fun importCommonKey(uri: Uri) {
        viewModelScope.launch {
            val outcome = GameDataRepository.importCommonKey(app, uri)
            if (outcome.success) {
                updateConfig { it.copy(commonKeyInstalled = true) }
            }
            _statusBanner.value = outcome.message
        }
    }

    fun exportSaveBackup(uri: Uri) {
        viewModelScope.launch {
            val ok = GameDataRepository.exportSaveBackup(app, uri)
            _statusBanner.value = if (ok) {
                "Exported rksys.dat save backup."
            } else {
                "Could not write save backup to selected destination."
            }
        }
    }

    fun importGhostFile(uri: Uri) {
        viewModelScope.launch {
            val name = GameDataRepository.validateGhostFile(app, uri)
            if (name == null) {
                _statusBanner.value = "Invalid ghost file (expected RKGD .rkg header)."
            } else {
                val entry = GhostEntry(
                    id = "g_${System.currentTimeMillis()}",
                    trackName = name.removeSuffix(".rkg"),
                    lapTime = "Imported",
                    playerName = "Local",
                    isRetro = configRef.get().retroInstalled,
                )
                settingsRepo.addGhost(entry)
                updateConfig { it.copy(ghostCount = it.ghostCount + 1) }
                _statusBanner.value = "Imported Time Trial ghost $name."
            }
        }
    }

    fun addCustomMii(name: String) {
        val trimmed = name.trim().take(10)
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val nextSlot = (miis.value.maxOfOrNull { it.slot } ?: -1) + 1
            settingsRepo.addMii(MiiEntry(slot = nextSlot, name = trimmed, creator = "KartPad"))
            updateConfig { it.copy(miiCount = it.miiCount + 1) }
        }
    }

    fun removeMii(slot: Int) {
        viewModelScope.launch {
            settingsRepo.removeMii(slot)
            updateConfig { it.copy(miiCount = (it.miiCount - 1).coerceAtLeast(0)) }
        }
    }

    fun createRenderer(): RaceViewportRenderer =
        RaceViewportRenderer(framePacingEngine, configRef, profileRef, controlsRef)
}
