package dev.kartpad.android

import android.content.Context
import android.view.SurfaceHolder
import org.libsdl.app.SDLSurface

/** Holds Aurora's native surface lock across SDL's Java/native mutations. */
internal class KartPadSurface(context: Context) : SDLSurface(context) {
    private external fun nativeBeginSurfaceMutation()
    private external fun nativeEndSurfaceMutation(ready: Boolean)

    init {
        // Run before the first native surface becomes ready so the runtime sees the profile's
        // renderer, resolution and speed defaults on this launch.
        KartPadDeviceTuning.applyOnce(context.applicationContext)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        nativeBeginSurfaceMutation()
        try {
            super.surfaceCreated(holder)
            KartPadFramePacing.apply(holder.surface)
        } finally {
            nativeEndSurfaceMutation(true)
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        nativeBeginSurfaceMutation()
        try {
            super.surfaceChanged(holder, format, width, height)
            // Vendor display policy can replace the Surface or mode during rotation/resume.
            KartPadFramePacing.apply(holder.surface)
        } finally {
            nativeEndSurfaceMutation(true)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        nativeBeginSurfaceMutation()
        try {
            KartPadFramePacing.clear(holder.surface)
            super.surfaceDestroyed(holder)
        } finally {
            nativeEndSurfaceMutation(false)
        }
    }
}
