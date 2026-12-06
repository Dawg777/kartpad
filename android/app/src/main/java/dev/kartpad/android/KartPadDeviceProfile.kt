package dev.kartpad.android

/**
 * Conservative device matching and defaults for hardware with measured KartPad reports.
 *
 * This file deliberately contains no Android framework types so its matching rules can be tested
 * on the host. A match must never depend on a marketing name alone: regional device names vary,
 * while Build manufacturer/model/device and the probed GPU renderer provide independent signals.
 */
internal object KartPadDeviceProfile {
    data class Identity(
        val manufacturer: String,
        val model: String,
        val device: String,
        val socModel: String,
        val gpuRenderer: String,
    )

    data class Profile(
        val id: String,
        val label: String,
        val preferredSpeed: KartPadSpeedPreset,
        val resolutionScale: Float,
        val frameInterpolationFps: Int,
        val notes: List<String>,
    )

    private fun String.has(value: String): Boolean = contains(value, ignoreCase = true)

    /**
     * Honor Pad V9 sold with Dimensity 8350 and Mali-G615 MC6.
     *
     * Honor has reused tablet marketing names across regions, so require Honor plus either the
     * model name, Dimensity/8350 SoC identity, or the expected Mali renderer. The resulting profile
     * is intentionally a stable 60 FPS starting point, not an unverified 120 FPS promise.
     */
    fun match(identity: Identity): Profile? {
        val honor = identity.manufacturer.has("honor") || identity.model.has("honor")
        val padV9 = identity.model.has("pad v9") || identity.device.has("pad_v9") ||
            identity.device.has("padv9")
        val dimensity8350 = identity.socModel.has("8350") || identity.socModel.has("dimensity 8350")
        val maliG615 = identity.gpuRenderer.has("mali-g615")
        if (honor && (padV9 || dimensity8350 || maliG615)) {
            return Profile(
                id = "honor-pad-v9-dimensity-8350",
                label = "Honor Pad V9 · Dimensity 8350",
                preferredSpeed = KartPadSpeedPreset.BEST_QUALITY,
                resolutionScale = 1f,
                frameInterpolationFps = 0,
                notes = listOf(
                    "Start at 1× internal render resolution. The tablet still outputs fullscreen at the display's native mode; higher internal scales add GPU work without fixing CPU-limited frame times.",
                    "Use Classic (Vulkan) first. WiiCompiled 0.9 Beta is worth testing, but keep it only if a 10-minute race has better frame-time consistency.",
                    "Keep 120 FPS interpolation off for competitive online play until a device capture proves stable pacing. Mario Kart Wii simulation remains 60 Hz; interpolation does not reduce game or network latency.",
                    "Use Honor Performance mode and a 60 Hz display mode for the first baseline. Higher panel refresh rates can improve touch/display timing but cannot turn a 60 Hz game simulation into 120 or 180 Hz.",
                ),
            )
        }
        return null
    }
}
