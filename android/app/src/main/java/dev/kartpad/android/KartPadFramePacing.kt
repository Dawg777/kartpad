package dev.kartpad.android

import android.os.Build
import android.util.Log
import android.view.Surface

/**
 * Gives Android's compositor an explicit cadence for KartPad's 60 Hz simulation.
 *
 * Leaving the frame rate unspecified lets high-refresh-rate vendor firmware choose a display mode
 * whose cadence does not divide cleanly by 60. That produces visible judder even when the game
 * itself finishes every frame on time. This request does not cap rendering or add a sleep; it tells
 * SurfaceFlinger to choose a compatible mode and phase-lock presentation to the game.
 */
internal object KartPadFramePacing {
    private const val TAG = "KartPadFramePacing"
    private const val GAME_HZ = 60f

    fun apply(surface: Surface) {
        if (Build.VERSION.SDK_INT < 30 || !surface.isValid) return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                surface.setFrameRate(
                    GAME_HZ,
                    Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                    Surface.CHANGE_FRAME_RATE_ALWAYS,
                )
            } else {
                surface.setFrameRate(GAME_HZ, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
            }
            Log.i(TAG, "Requested fixed-source 60 Hz presentation")
        } catch (error: IllegalStateException) {
            // A surface can become invalid between SurfaceHolder's callback and this call.
            Log.w(TAG, "Surface disappeared before the 60 Hz request", error)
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
