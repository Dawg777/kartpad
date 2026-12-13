package dev.kartpad.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dev.kartpad.android.data.SettingsRepository
import dev.kartpad.android.updater.RetroRewindAutoUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KartPadApp : Application() {
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        appScope.launch {
            val config = settingsRepository.currentConfig()
            RetroRewindAutoUpdateScheduler.syncPeriodicCheck(
                context = applicationContext,
                enabled = config.retroAutoUpdateEnabled,
                wifiOnly = config.retroAutoCheckWifiOnly,
            )
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_RETRO_UPDATES,
                getString(R.string.retro_rewind_notif_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Background Retro Rewind pack verification and automatic updates"
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_RETRO_UPDATES = "kartpad_retro_updates"
    }
}
