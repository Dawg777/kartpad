package dev.kartpad.android.engine

import android.app.Activity
import android.app.GameManager
import android.app.GameState
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PerformanceHintManager
import android.os.PowerManager
import android.os.Process
import android.view.Display
import android.view.Surface
import android.view.Window
import dev.kartpad.android.data.KartPadConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

data class TelemetrySnapshot(
    val currentFps: Float = 0f,
    val onePercentLowFps: Float = 0f,
    val avgFrameMs: Float = 0f,
    val p95FrameMs: Float = 0f,
    val maxStutterMs: Float = 0f,
    val stutterCount: Int = 0,
    val targetFps: Int = 60,
    val internalWidth: Int = 1320,
    val internalHeight: Int = 792,
    val activeDisplayHz: Float = 60f,
    val adpfActive: Boolean = false,
    val sustainedActive: Boolean = false,
    val thermalFactor: Float = 1.0f,
    val thermalStatusLabel: String = "Nominal",
    val recentFrameTimesMs: List<Float> = emptyList(),
)

/**
 * Coordinates Android Dynamic Performance Framework (ADPF) PerformanceHintManager.Session,
 * GameManager.setGameState, Display refresh rate locking, Window.setSustainedPerformanceMode,
 * thermal step-down scaling, and rolling 1% low / P95 frametime statistics.
 */
class FramePacingEngine(private val context: Context) {

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    private val frameWindowSize = 180
    private val frameRingMs = FloatArray(frameWindowSize)
    private var frameCount = 0
    private var frameCursor = 0
    private var stutterTotal = 0
    private var lastFrameStartNs = 0L
    private var lastPublishNs = 0L

    private var hintSession: PerformanceHintManager.Session? = null
    private var hintSessionTid: Int = -1
    private var currentTargetNs: Long = 16_666_667L
    private var currentThermalFactor: Float = 1.0f
    private var currentThermalLabel: String = "Nominal"
    private var currentDisplayHz: Float = 60f
    private var currentInternalW: Int = 1320
    private var currentInternalH: Int = 792
    private var sustainedEnabled: Boolean = false

    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null
    private var isThermalRegistered = false

    fun applyWindowAndDisplayTuning(
        activity: Activity,
        config: KartPadConfig,
        inGameplay: Boolean,
    ) {
        currentTargetNs = (1_000_000_000L / config.targetFps.coerceIn(30, 120))
        val (w, h) = DeviceOptimizer.internalFramebufferSize(config, currentThermalFactor)
        currentInternalW = w
        currentInternalH = h

        // 1. Sustained performance mode (prevents thermal boost-collapse oscillation on long races)
        runCatching {
            activity.window.setSustainedPerformanceMode(config.sustainedPerformance && inGameplay)
            sustainedEnabled = config.sustainedPerformance && inGameplay
        }

        // 2. GameManager GameState hint (Android 13+) for uninterruptible scheduler priority
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val gm = context.getSystemService(GameManager::class.java)
                val state = if (inGameplay) {
                    GameState(
                        /* isLoading = */ false,
                        GameState.MODE_GAMEPLAY_UNINTERRUPTIBLE,
                    )
                } else {
                    GameState(
                        /* isLoading = */ false,
                        GameState.MODE_NONE,
                    )
                }
                gm?.setGameState(state)
            }
        }

        // 3. Match display refresh rate to integer multiple of targetFps (60Hz or 120Hz)
        // Crucial for Honor Pad V9 144Hz LTPO/VRR panels where 144Hz creates asymmetric 60 FPS pacing!
        applyDisplayRefreshLock(activity.window, config)
    }

    private fun applyDisplayRefreshLock(window: Window, config: KartPadConfig) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val currentMode = display.mode
        currentDisplayHz = currentMode?.refreshRate ?: 60f

        if (!config.matchDisplayRefresh) return

        val desiredHz = when {
            config.targetFps >= 120 -> 120f
            else -> 60f
        }
        val bestMode = selectBestDisplayMode(display, currentMode, desiredHz)
        if (bestMode != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val lp = window.attributes
            if (lp.preferredDisplayModeId != bestMode.modeId) {
                lp.preferredDisplayModeId = bestMode.modeId
                window.attributes = lp
            }
            currentDisplayHz = bestMode.refreshRate
        }
    }

    fun lockSurfaceFrameRate(surface: Surface?, config: KartPadConfig) {
        if (surface == null || !surface.isValid || !config.matchDisplayRefresh) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                surface.setFrameRate(
                    config.targetFps.toFloat(),
                    Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                    Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS,
                )
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                surface.setFrameRate(
                    config.targetFps.toFloat(),
                    Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                )
            }
        }
    }

    fun startThermalMonitoring(config: KartPadConfig) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            updateThermalScale(pm.currentThermalStatus, config.thermalAutoScale)
            if (!isThermalRegistered) {
                val listener = PowerManager.OnThermalStatusChangedListener { status ->
                    updateThermalScale(status, config.thermalAutoScale)
                }
                runCatching {
                    pm.addThermalStatusListener(listener)
                    thermalListener = listener
                    isThermalRegistered = true
                }
            }
        }
    }

    fun stopThermalMonitoring() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isThermalRegistered) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            thermalListener?.let { listener ->
                runCatching { pm?.removeThermalStatusListener(listener) }
            }
        }
        isThermalRegistered = false
        thermalListener = null
    }

    private fun updateThermalScale(status: Int, autoScaleEnabled: Boolean) {
        val (label, factor) = when (status) {
            PowerManager.THERMAL_STATUS_NONE -> "Nominal" to 1.0f
            PowerManager.THERMAL_STATUS_LIGHT -> "Light" to if (autoScaleEnabled) 0.90f else 1.0f
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate" to if (autoScaleEnabled) 0.80f else 1.0f
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe" to if (autoScaleEnabled) 0.68f else 1.0f
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN,
            -> "Critical" to if (autoScaleEnabled) 0.55f else 1.0f
            else -> "Nominal" to 1.0f
        }
        currentThermalLabel = label
        currentThermalFactor = factor
    }

    /**
     * Must be called on the GL render thread so ADPF boosts the exact thread doing GPU/GX work.
     */
    fun ensureAdpfSessionOnRenderThread(config: KartPadConfig) {
        if (!config.adpfPerformanceHints || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            closeAdpfSession()
            return
        }
        val renderTid = Process.myTid()
        val targetNs = 1_000_000_000L / config.targetFps.coerceIn(30, 120)
        if (hintSession != null && hintSessionTid == renderTid) {
            if (currentTargetNs != targetNs) {
                currentTargetNs = targetNs
                runCatching { hintSession?.updateTargetWorkDuration(targetNs) }
            }
            return
        }
        closeAdpfSession()
        val phm = context.getSystemService(PerformanceHintManager::class.java) ?: return
        runCatching {
            hintSession = phm.createHintSession(intArrayOf(renderTid), targetNs)
            hintSessionTid = renderTid
            currentTargetNs = targetNs
        }
    }

    fun closeAdpfSession() {
        runCatching { hintSession?.close() }
        hintSession = null
        hintSessionTid = -1
    }

    fun resetTelemetry() {
        frameCount = 0
        frameCursor = 0
        stutterTotal = 0
        lastFrameStartNs = 0L
        lastPublishNs = 0L
        _telemetry.value = _telemetry.value.copy(
            currentFps = 0f,
            onePercentLowFps = 0f,
            avgFrameMs = 0f,
            p95FrameMs = 0f,
            maxStutterMs = 0f,
            stutterCount = 0,
            recentFrameTimesMs = emptyList(),
        )
    }

    fun onRenderFrameBegin(): Long {
        val now = System.nanoTime()
        if (lastFrameStartNs > 0L) {
            val deltaMs = ((now - lastFrameStartNs) / 1_000_000f).coerceIn(1f, 250f)
            recordFrameInterval(deltaMs, now)
        }
        lastFrameStartNs = now
        return now
    }

    fun onRenderFrameEnd(frameStartNs: Long, config: KartPadConfig) {
        val workNs = (System.nanoTime() - frameStartNs).coerceAtLeast(100_000L)
        if (config.adpfPerformanceHints && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { hintSession?.reportActualWorkDuration(workNs) }
        }
    }

    private fun recordFrameInterval(deltaMs: Float, nowNs: Long) {
        frameRingMs[frameCursor] = deltaMs
        frameCursor = (frameCursor + 1) % frameWindowSize
        if (frameCount < frameWindowSize) frameCount++

        val targetMs = (currentTargetNs / 1_000_000f).coerceAtLeast(8f)
        if (deltaMs > targetMs * 1.45f) {
            stutterTotal++
        }

        if (nowNs - lastPublishNs >= 180_000_000L && frameCount >= 8) {
            lastPublishNs = nowNs
            publishSnapshot(targetMs)
        }
    }

    private fun publishSnapshot(targetMs: Float) {
        val sample = FloatArray(frameCount)
        val oldestIndex = if (frameCount < frameWindowSize) 0 else frameCursor
        for (i in 0 until frameCount) {
            sample[i] = frameRingMs[(oldestIndex + i) % frameWindowSize]
        }

        val avgMs = sample.average().toFloat().coerceAtLeast(1f)
        val sorted = sample.sortedArray()
        val p95 = sorted[((sorted.size - 1) * 0.95f).roundToInt()]
        val p99 = sorted[((sorted.size - 1) * 0.99f).roundToInt()]
        val maxMs = sorted.last()
        val tail = sample.takeLast(48)

        _telemetry.value = TelemetrySnapshot(
            currentFps = (1000f / avgMs).coerceIn(1f, 240f),
            onePercentLowFps = (1000f / p99.coerceAtLeast(1f)).coerceIn(1f, 240f),
            avgFrameMs = avgMs,
            p95FrameMs = p95,
            maxStutterMs = maxMs,
            stutterCount = stutterTotal,
            targetFps = (1000f / targetMs).roundToInt(),
            internalWidth = currentInternalW,
            internalHeight = currentInternalH,
            activeDisplayHz = currentDisplayHz,
            adpfActive = hintSession != null,
            sustainedActive = sustainedEnabled,
            thermalFactor = currentThermalFactor,
            thermalStatusLabel = currentThermalLabel,
            recentFrameTimesMs = tail,
        )
    }

    private fun selectBestDisplayMode(
        display: Display,
        currentMode: Display.Mode?,
        desiredHz: Float,
    ): Display.Mode? {
        val currentW = currentMode?.physicalWidth ?: return null
        val currentH = currentMode.physicalHeight
        val sameResModes = display.supportedModes.filter {
            it.physicalWidth == currentW && it.physicalHeight == currentH
        }
        if (sameResModes.isEmpty()) return null

        // Prefer exact match (60Hz or 120Hz), then integer multiple (120Hz for 60 FPS), avoiding 144Hz mismatch for 60 FPS
        return sameResModes.minByOrNull { mode ->
            val hz = mode.refreshRate
            val exactPenalty = abs(hz - desiredHz)
            val integerPenalty = if (abs(hz % desiredHz) < 0.8f || abs(desiredHz - hz) < 0.8f) 0f else 100f
            exactPenalty + integerPenalty
        }
    }
}
