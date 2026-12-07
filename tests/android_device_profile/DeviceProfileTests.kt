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
    check(exact.id == "honor-pad-v9-dimensity-8350-v2")
    check(exact.preferredEngine == KartPadNativeRuntime.WIICOMPILED)
    check(exact.preferredSpeed == KartPadSpeedPreset.BEST_QUALITY)
    check(exact.resolutionScale == 1f)
    check(exact.frameInterpolationFps == 0)

    check(profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "HONOR", model = "tablet", device = "unknown",
        socModel = "MediaTek Dimensity 8350", gpuRenderer = "Mali-G615 MC6",
    )) != null)
    check(profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "OPPO", model = "Pad", device = "pad",
        socModel = "Dimensity 8350", gpuRenderer = "Mali-G615 MC6",
    )) == null)
    check(profiles.match(KartPadDeviceProfile.Identity(
        manufacturer = "HONOR", model = "Pad X8", device = "x8",
        socModel = "MediaTek MT8786", gpuRenderer = "Mali-G52",
    )) == null)
    println("PASS: Honor Pad V9 performance profile")
}
