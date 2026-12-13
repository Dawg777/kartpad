package dev.kartpad.android.data

import kotlinx.serialization.Serializable

@Serializable
enum class GameProfile(val id: String, val title: String, val subtitle: String) {
    BASE("base", "Mario Kart Wii", "PAL RMCP01 rev 0 · Native ARM64"),
    RETRO_REWIND("retro_rewind", "Retro Rewind", "Custom Tracks · Retro WFC Online"),
}

@Serializable
enum class LaunchPreference(val id: String, val label: String) {
    ASK("ask", "Ask every time"),
    BASE("base", "Mario Kart Wii"),
    RETRO_REWIND("retro_rewind", "Retro Rewind"),
}

@Serializable
enum class GraphicsEngine(val id: String, val label: String, val description: String) {
    WIICOMPILED(
        "wiicompiled",
        "WiiCompiled 0.9 Native GX (Off-Thread)",
        "Offloads GX/FIFO command decoding off the game thread (-25% main CPU) & enables 120 FPS frame-pacing",
    ),
    CLASSIC(
        "classic",
        "Classic (Vulkan Sync)",
        "Legacy single-thread GX pipeline with extra Adreno driver workarounds",
    ),
}

@Serializable
enum class SpeedPreset(
    val label: String,
    val description: String,
    val targetFps: Int,
    val simplerComputerKarts: Boolean,
) {
    SMOOTHEST("Smoothest", "30 FPS races + simpler AI karts for thermal longevity", 30, true),
    BALANCED("Balanced", "60 FPS locked + simpler AI karts for steady 1% lows", 60, true),
    BEST_QUALITY("Best Quality", "60 FPS locked + full-detail AI karts", 60, false),
    ULTRA_120("120 FPS Pro", "120 FPS frame-paced off-thread GX for 120/144Hz tablets", 120, true),
    CUSTOM("Custom", "User-tuned render scale, pacing & GX parameters", 60, false),
}

@Serializable
enum class AspectRatioMode(val id: Int, val label: String) {
    ORIGINAL_4_3(0, "Original 4:3"),
    WIDESCREEN_16_9(1, "16:9 Widescreen"),
    FILL_SCREEN(2, "Fill Screen (Tablet Edge-to-Edge)"),
}

@Serializable
enum class HudSize(val id: Int, val label: String) {
    SMALL(0, "Compact"),
    MEDIUM(1, "Medium"),
    LARGE(2, "Large"),
}

@Serializable
enum class RenderScaleOption(val scale: Float, val label: String, val detail: String) {
    HALF(0.5f, "0.5× (240p)", "Maximum GPU headroom"),
    THREE_QUARTERS(0.75f, "0.75× (360p)", "Light battery-saver scale"),
    NATIVE_WII(1.0f, "1× (Wii 480p)", "640×528 internal · Zero fill-rate bottleneck"),
    BALANCED_HD(1.25f, "1.25× (600p)", "Sharp HUD + locked 60/120 FPS"),
    TABLET_OPTIMAL(1.5f, "1.5× (720p Optimal)", "Recommended for Honor Pad V9 / Dimensity 8350"),
    FULL_HD(2.0f, "2× (1080p)", "High fidelity · Heavy Mali-G615 bandwidth"),
    QHD_3X(3.0f, "3× (1440p)", "Ultra detail · May throttle on long sessions"),
}

@Serializable
data class TouchControlOffset(
    val id: String,
    val normX: Float,
    val normY: Float,
    val scale: Float = 1.0f,
    val hidden: Boolean = false,
)

@Serializable
data class KartPadConfig(
    val darkMode: Boolean = true,
    val launchPreference: LaunchPreference = LaunchPreference.ASK,
    val graphicsEngine: GraphicsEngine = GraphicsEngine.WIICOMPILED,
    val targetFps: Int = 60,
    val simplerComputerKarts: Boolean = false,
    val renderScale: Float = 1.5f,
    val decoupleFromNativeDisplay: Boolean = true,
    val aspectMode: AspectRatioMode = AspectRatioMode.FILL_SCREEN,
    val showFpsHud: Boolean = true,
    val hudSize: HudSize = HudSize.MEDIUM,
    val disableBloom: Boolean = false,
    val disableCopyFilter: Boolean = true,
    val skipUnreadyPipelines: Boolean = true,
    val precompileShadersAtLaunch: Boolean = true,
    val adpfPerformanceHints: Boolean = true,
    val unbufferedInput: Boolean = true,
    val matchDisplayRefresh: Boolean = true,
    val sustainedPerformance: Boolean = true,
    val thermalAutoScale: Boolean = true,
    // Retro Rewind Auto-Updater
    val retroAutoUpdateEnabled: Boolean = true,
    val retroAutoCheckWifiOnly: Boolean = false,
    val retroInstalledVersion: String = "6.14.0",
    val retroLatestKnownVersion: String = "6.14.0",
    val retroLastCheckEpochMs: Long = 0L,
    val retroInstalled: Boolean = true,
    val retroModsCount: Int = 0,
    val retroMusicCustomEnabled: Boolean = false,
    // Game Data & Profile
    val gameDataImported: Boolean = false,
    val gameDataFileCount: Int = 0,
    val gameDataLabel: String = "Not imported yet",
    val commonKeyInstalled: Boolean = false,
    val hdTexturesEnabled: Boolean = false,
    val hdTexturesCount: Int = 0,
    val miiCount: Int = 4,
    val ghostCount: Int = 2,
    val countryCode: String = "GB",
    val wfcServerHost: String = "nas.play.rwfc.net",
    val privateServerEnabled: Boolean = false,
    // Controls & Audio
    val touchOpacity: Float = 0.82f,
    val touchScale: Float = 1.0f,
    val touchAutoAccelerate: Boolean = true,
    val touchItemHold: Boolean = false,
    val hideTouchOnController: Boolean = true,
    val controllerAutoAccelerate: Boolean = false,
    val controllerRumble: Boolean = true,
    val controllerRumbleStrength: Int = 100,
    val motionSteeringEnabled: Boolean = false,
    val motionSteeringInverted: Boolean = false,
    val motionSteeringSensitivity: Float = 1.0f,
    val shakeToTrick: Boolean = false,
    val shakeWithController: Boolean = false,
    val shakeSensitivity: Int = 1,
    val customAudioMix: Boolean = false,
    val musicVolumePercent: Int = 100,
    val sfxVolumePercent: Int = 100,
    val playerAssignments: List<String> = listOf("Automatic", "No controller", "No controller", "No controller"),
    val buttonMappings: Map<String, String> = mapOf(
        "A (Gas)" to "South (A / Cross)",
        "B (Brake / Drift)" to "East (B / Circle)",
        "X (Look Back)" to "West (X / Square)",
        "Y (Rear View)" to "North (Y / Triangle)",
        "L (Item)" to "L1 / L2 Trigger",
        "R (Hop / Drift)" to "R1 / R2 Trigger",
        "D-Pad Up (Trick / Wheelie)" to "D-Pad Up",
        "Start (Pause)" to "Start / Options",
    ),
) {
    val speedPreset: SpeedPreset
        get() = when {
            targetFps == 30 && simplerComputerKarts -> SpeedPreset.SMOOTHEST
            targetFps == 60 && simplerComputerKarts -> SpeedPreset.BALANCED
            targetFps == 60 && !simplerComputerKarts -> SpeedPreset.BEST_QUALITY
            targetFps == 120 && simplerComputerKarts -> SpeedPreset.ULTRA_120
            else -> SpeedPreset.CUSTOM
        }

    val retroUpdateAvailable: Boolean
        get() = compareVersions(retroLatestKnownVersion, retroInstalledVersion) > 0

    companion object {
        fun compareVersions(left: String, right: String): Int {
            val l = left.split('.').map { it.toIntOrNull() ?: 0 }
            val r = right.split('.').map { it.toIntOrNull() ?: 0 }
            val max = maxOf(l.size, r.size)
            for (i in 0 until max) {
                val lv = l.getOrElse(i) { 0 }
                val rv = r.getOrElse(i) { 0 }
                if (lv != rv) return lv.compareTo(rv)
            }
            return 0
        }
    }
}

@Serializable
data class BenchmarkRecord(
    val id: Long = System.currentTimeMillis(),
    val timestampMs: Long = System.currentTimeMillis(),
    val profileLabel: String,
    val engineLabel: String,
    val renderScale: Float,
    val targetFps: Int,
    val avgFps: Float,
    val onePercentLowFps: Float,
    val p95FrameMs: Float,
    val maxStutterMs: Float,
    val adpfActive: Boolean,
    val thermalStatus: String,
)

@Serializable
data class MiiEntry(
    val slot: Int,
    val name: String,
    val creator: String,
)

@Serializable
data class GhostEntry(
    val id: String,
    val trackName: String,
    val lapTime: String,
    val playerName: String,
    val isRetro: Boolean,
)
