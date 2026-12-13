package dev.kartpad.android.engine

import android.app.ActivityManager
import android.app.GameManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import dev.kartpad.android.data.GraphicsEngine
import dev.kartpad.android.data.KartPadConfig
import java.io.File
import kotlin.math.roundToInt

data class DeviceHardwareProfile(
    val deviceTitle: String,
    val socLabel: String,
    val androidVersionLabel: String,
    val totalRamGb: Float,
    val physicalWidthPx: Int,
    val physicalHeightPx: Int,
    val maxRefreshHz: Float,
    val activeRefreshHz: Float,
    val vulkanSupported: Boolean,
    val gameModeLabel: String,
    val thermalStatusLabel: String,
    val thermalHeadroom: Float?,
    val cpuClusterMhz: List<Int>,
    val isHighResTablet: Boolean,
    val isMediaTekDimensity: Boolean,
    val isHonorDevice: Boolean,
    val recommendedScale: Float,
    val recommendedFps: Int,
    val optimizationSummary: String,
)

object DeviceOptimizer {

    fun inspect(context: Context): DeviceHardwareProfile {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceTitle = if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model".trim()
        }

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty().trim()
        } else {
            ""
        }
        val socMfg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.orEmpty().trim()
        } else {
            ""
        }
        val boardHint = Build.HARDWARE.orEmpty()
        val socLabel = listOf(socMfg, socModel)
            .filter { it.isNotBlank() && it != "unknown" }
            .joinToString(" ")
            .ifBlank { boardHint.ifBlank { "ARM64 SoC" } }

        val isDimensity = socLabel.contains("MT", ignoreCase = true) ||
            socLabel.contains("Dimensity", ignoreCase = true) ||
            socLabel.contains("MediaTek", ignoreCase = true) ||
            boardHint.contains("mt", ignoreCase = true)
        val isHonor = manufacturer.contains("HONOR", ignoreCase = true)

        val memInfo = ActivityManager.MemoryInfo()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.getMemoryInfo(memInfo)
        val ramGb = (memInfo.totalMem.toFloat() / (1024f * 1024f * 1024f))

        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val mode = display?.mode
        val physicalW = mode?.physicalWidth ?: context.resources.displayMetrics.widthPixels
        val physicalH = mode?.physicalHeight ?: context.resources.displayMetrics.heightPixels
        val activeHz = mode?.refreshRate ?: 60f
        val maxHz = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: activeHz

        val isHighResTablet = maxOf(physicalW, physicalH) >= 2200 || minOf(physicalW, physicalH) >= 1400

        val vulkanSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        } else {
            false
        }

        val gameModeLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val gm = context.getSystemService(GameManager::class.java)
            when (gm?.gameMode) {
                GameManager.GAME_MODE_PERFORMANCE -> "Performance"
                GameManager.GAME_MODE_BATTERY -> "Battery Saver"
                GameManager.GAME_MODE_STANDARD -> "Standard"
                GameManager.GAME_MODE_CUSTOM -> "Custom"
                else -> "Unrestricted"
            }
        } else {
            "Legacy"
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (pm?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light Warmth"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN,
                -> "Emergency"
                else -> "Nominal"
            }
        } else {
            "Nominal"
        }

        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { pm?.getThermalHeadroom(0) }
                .getOrNull()
                ?.takeIf { !it.isNaN() && it >= 0f }
        } else {
            null
        }

        val cpuMhz = readCpuClusterFrequenciesMhz()

        val recommendedScale = when {
            isHighResTablet && isDimensity -> 1.5f
            isHighResTablet -> 1.25f
            else -> 1.5f
        }
        val recommendedFps = if (maxHz >= 119f && (isDimensity || ramGb >= 7.5f)) 120 else 60

        val summary = buildString {
            if (isHighResTablet) {
                append("Decouples 480p GX framebuffer (${(640 * recommendedScale).roundToInt()}×${(528 * recommendedScale).roundToInt()}) from ${physicalW}×${physicalH} panel")
            } else {
                append("Locks ${recommendedScale}× internal framebuffer with zero-stutter pipeline prewarm")
            }
            if (isDimensity || isHonor) {
                append(" · ADPF boosts MediaTek big cores & prevents touch-idle throttling")
            }
        }

        val androidLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

        return DeviceHardwareProfile(
            deviceTitle = deviceTitle.ifBlank { "Android Device" },
            socLabel = socLabel,
            androidVersionLabel = androidLabel,
            totalRamGb = ramGb,
            physicalWidthPx = physicalW,
            physicalHeightPx = physicalH,
            maxRefreshHz = maxHz,
            activeRefreshHz = activeHz,
            vulkanSupported = vulkanSupported,
            gameModeLabel = gameModeLabel,
            thermalStatusLabel = thermalLabel,
            thermalHeadroom = headroom,
            cpuClusterMhz = cpuMhz,
            isHighResTablet = isHighResTablet,
            isMediaTekDimensity = isDimensity,
            isHonorDevice = isHonor,
            recommendedScale = recommendedScale,
            recommendedFps = recommendedFps,
            optimizationSummary = summary,
        )
    }

    /**
     * Applies the full Honor Pad V9 / Dimensity 8350 / high-refresh tablet zero-stutter preset:
     * - Off-thread WiiCompiled GX pipeline
     * - Decoupled 1.5x internal resolution (960x792) instead of crushing 2800x1752 native fill-rate
     * - ADPF performance hint sessions + unbuffered touch dispatch + integer refresh lock
     * - Full shader prewarm + unready shader skip + copy filter off + simpler AI karts at 120 FPS
     */
    fun applyTabletProOptimization(
        current: KartPadConfig,
        profile: DeviceHardwareProfile,
        targetFps: Int = 60,
    ): KartPadConfig {
        val safeFps = if (targetFps == 120 && profile.maxRefreshHz >= 119f) 120 else 60
        return current.copy(
            graphicsEngine = GraphicsEngine.WIICOMPILED,
            targetFps = safeFps,
            renderScale = if (safeFps == 120 && profile.isHighResTablet) 1.25f else profile.recommendedScale,
            decoupleFromNativeDisplay = true,
            simplerComputerKarts = safeFps >= 120,
            disableCopyFilter = true,
            disableBloom = safeFps >= 120,
            skipUnreadyPipelines = true,
            precompileShadersAtLaunch = true,
            adpfPerformanceHints = true,
            unbufferedInput = true,
            matchDisplayRefresh = true,
            sustainedPerformance = true,
            thermalAutoScale = true,
            showFpsHud = true,
        )
    }

    fun internalFramebufferSize(config: KartPadConfig, thermalFactor: Float = 1.0f): Pair<Int, Int> {
        val baseW = when (config.aspectMode) {
            dev.kartpad.android.data.AspectRatioMode.ORIGINAL_4_3 -> 640
            dev.kartpad.android.data.AspectRatioMode.WIDESCREEN_16_9 -> 854
            dev.kartpad.android.data.AspectRatioMode.FILL_SCREEN -> 880
        }
        val baseH = 528
        val effectiveScale = (config.renderScale * thermalFactor).coerceIn(0.5f, 3.0f)
        val w = (baseW * effectiveScale).roundToInt().coerceIn(320, 2560)
        val h = (baseH * effectiveScale).roundToInt().coerceIn(240, 1600)
        // Align to multiples of 8 for clean Mali / Adreno tile-binning alignment
        return ((w + 7) and 7.inv()) to ((h + 7) and 7.inv())
    }

    private fun readCpuClusterFrequenciesMhz(): List<Int> {
        val sampleCores = listOf(0, 4, 7)
        return sampleCores.mapNotNull { cpu ->
            runCatching {
                val file = File("/sys/devices/system/cpu/cpu$cpu/cpufreq/scaling_cur_freq")
                if (file.exists()) {
                    val khz = file.readText().trim().toLongOrNull() ?: return@runCatching null
                    (khz / 1000L).toInt()
                } else {
                    null
                }
            }.getOrNull()
        }
    }
}
