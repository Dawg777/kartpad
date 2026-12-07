package dev.kartpad.android

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.view.WindowManager

/** Android-side performance policy for long, latency-sensitive races. */
internal object KartPadPerformanceMode {
    private const val TAG = "KartPadPerformance"

    fun apply(context: Context) {
        val activity = context.findActivity() ?: return
        if (Build.VERSION.SDK_INT >= 24) {
            val power = activity.getSystemService(PowerManager::class.java)
            if (power?.isSustainedPerformanceModeSupported == true) {
                activity.window.setSustainedPerformanceMode(true)
                Log.i(TAG, "Enabled sustained-performance mode")
            }
        }
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    fun clear(context: Context) {
        val activity = context.findActivity() ?: return
        if (Build.VERSION.SDK_INT >= 24) {
            activity.window.setSustainedPerformanceMode(false)
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
