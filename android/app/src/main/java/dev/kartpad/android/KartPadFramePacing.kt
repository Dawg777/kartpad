package dev.kartpad.android

import android.os.Build
import android.util.Log
import android.view.Surface

/** Keeps SurfaceFlinger presentation aligned with the active race output cadence. */
internal object KartPadFramePacing {
    private const val TAG = "KartPadFramePacing"
    private const val GAME_HZ = 60f

    /** Pure policy entry point kept explicit for host-side contract tests. */
    fun requestedHz(frameInterpolationFps: Int): Float = when (frameInterpolationFps) {
        120 -> 120f
        180 -> 180f
        else -> GAME_HZ
    }

    fun apply(surface: Surface, frameInterpolationFps: Int) {
        if (Build.VERSION.SDK_INT < 30 || !surface.isValid) return
        val requestedHz = requestedHz(frameInterpolationFps)
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                surface.setFrameRate(
                    requestedHz,
                    Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                    Surface.CHANGE_FRAME_RATE_ALWAYS,
                )
            } else {
                surface.setFrameRate(requestedHz, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
            }
            Log.i(TAG, "Requested fixed-source $requestedHz Hz presentation")
        } catch (error: IllegalStateException) {
            // A surface can become invalid between SurfaceHolder's callback and this call.
            Log.w(TAG, "Surface disappeared before the $requestedHz Hz request", error)
        }
    }

    fun clear(surface: Surface) {
        if (Build.VERSION.SDK_INT < 30 || !surface.isValid) return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                surface.setFrameRate(
                    0f,
                    Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
                    Surface.CHANGE_FRAME_RATE_ALWAYS,
                )
            } else {
                surface.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
            }
        } catch (_: IllegalStateException) {
            // Destruction won the race; there is no live surface left to reset.
        }
    }
}
