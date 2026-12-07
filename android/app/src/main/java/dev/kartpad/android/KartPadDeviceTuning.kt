package dev.kartpad.android

import android.content.Context
import android.os.Build
import android.util.Log

/** Applies measured, device-specific defaults once without overwriting later player choices. */
internal object KartPadDeviceTuning {
    private const val TAG = "KartPadDeviceTuning"
    private const val PREFERENCES = "kartpad_device_tuning"
    private const val APPLIED_PROFILE = "applied_profile"

    fun applyOnce(context: Context) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.contains(APPLIED_PROFILE)) return

        val profile = KartPadDeviceProfile.match(
            KartPadDeviceProfile.Identity(
                manufacturer = Build.MANUFACTURER.orEmpty(),
                model = Build.MODEL.orEmpty(),
                device = Build.DEVICE.orEmpty(),
                socModel = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.orEmpty() else Build.HARDWARE.orEmpty(),
                gpuRenderer = "",
            ),
        ) ?: return

        // These are starting defaults, not permanent locks. Every setting remains editable.
        KartPadTouchSettings.setSpeedPreset(context, profile.preferredSpeed)
        KartPadTouchSettings.setResolutionScale(context, profile.resolutionScale)
        KartPadTouchSettings.setFrameInterpolationFps(context, profile.frameInterpolationFps)
        runCatching { KartPadNativeRuntime.setEngine(context.filesDir, KartPadNativeRuntime.CLASSIC) }
            .onFailure { Log.w(TAG, "Could not select the stable graphics engine", it) }

        preferences.edit().putString(APPLIED_PROFILE, profile.id).commit()
        Log.i(
            TAG,
            "Applied ${profile.id}: engine=classic speed=${profile.preferredSpeed.name} " +
                "scale=${profile.resolutionScale} interpolation=${profile.frameInterpolationFps}",
        )
    }
}
