package dev.kartpad.android

fun main() {
    val profiles = KartPadDeviceProfile
    val exact = profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "HONOR",
        model = "HONOR Pad V9",
        device = "pad_v9",
        socModel = "Dimensity 8350",
        gpuRenderer = "Mali-G615 MC6",
    ))
    check(exact != null)
    check(exact.id == "honor-pad-v9-dimensity-8350")
    check(exact.preferredSpeed == KartPadSpeedPreset.BEST_QUALITY)
    check(exact.resolutionScale == 1f)
    check(exact.frameInterpolationFps == 0)
    check(exact.notes.any { "60 Hz" in it })
    check(exact.notes.any { "online" in it })

    // Regional firmware may omit the marketing model but expose SoC/GPU strings.
    check(profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "HONOR",
        model = "tablet",
        device = "unknown",
        socModel = "MediaTek Dimensity 8350",
        gpuRenderer = "Mali-G615 MC6",
    )) != null)

    // A Mali-G615 in another manufacturer's product must not receive Honor-specific advice.
    check(profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "OPPO",
        model = "Pad",
        device = "pad",
        socModel = "Dimensity 8350",
        gpuRenderer = "Mali-G615 MC6",
    )) == null)

    // An unrelated Honor tablet must not match merely because the manufacturer is Honor.
    check(profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "HONOR",
        model = "Pad X8",
        device = "x8",
        socModel = "MediaTek MT8786",
        gpuRenderer = "Mali-G52",
    )) == null)

    println("PASS: Honor Pad V9 / Dimensity 8350 profile matching and conservative defaults")
}
