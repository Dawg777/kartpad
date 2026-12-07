package dev.kartpad.android

/** Host-testable device matching and measured starting profiles. */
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
        val preferredEngine: String,
        val preferredSpeed: KartPadSpeedPreset,
        val resolutionScale: Float,
        val frameInterpolationFps: Int,
        val notes: List<String>,
    )

    private fun String.has(value: String): Boolean = contains(value, ignoreCase = true)

    fun match(identity: Identity): Profile? {
        val honor = identity.manufacturer.has("honor") || identity.model.has("honor")
        val padV9 = identity.model.has("pad v9") || identity.device.has("pad_v9") ||
            identity.device.has("padv9")
        val dimensity8350 = identity.socModel.has("8350") || identity.socModel.has("dimensity 8350")
        val maliG615 = identity.gpuRenderer.has("mali-g615")
        if (!honor || !(padV9 || dimensity8350 || maliG615)) return null

        return Profile(
            id = "honor-pad-v9-dimensity-8350-v2",
            label = "Honor Pad V9 · Dimensity 8350",
            // This is the translated WiiCompiled path the requested PC comparison uses. Its
            // existing crash health guard still falls back to Classic after two bad starts.
            preferredEngine = KartPadNativeRuntime.WIICOMPILED,
            preferredSpeed = KartPadSpeedPreset.BEST_QUALITY,
            resolutionScale = 1f,
            frameInterpolationFps = 0,
            notes = listOf(
                "WiiCompiled Vulkan is the first-choice runtime; automatic crash fallback remains enabled.",
                "Start at 1×, establish stable 16.67 ms delivery, then raise render scale.",
                "Keep interpolation off for the competitive 60 FPS baseline; test 120 FPS separately.",
                "Sustained-performance mode trades battery life and heat for steadier clocks and 1% lows.",
            ),
        )
    }
}
