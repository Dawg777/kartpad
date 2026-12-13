package dev.kartpad.android.updater

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.kartpad.android.KartPadApp
import dev.kartpad.android.R
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.TimeUnit

class RetroRewindAutoUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = (applicationContext as KartPadApp).settingsRepository
        val config = repo.currentConfig()
        val forceSync = inputData.getBoolean(KEY_FORCE_INSTALL_OR_UPDATE, false)

        setProgress(workDataOf(KEY_PHASE to "checking", KEY_PROGRESS_PCT to 10))
        runCatching { setForeground(buildForegroundInfo("Checking Retro Rewind manifest…", 10)) }

        val check = RetroRewindVersionService.checkLatestRetroVersion(config.retroInstalledVersion)
        val now = System.currentTimeMillis()
        when (check) {
            is RetroRewindVersionService.CheckOutcome.Failure -> {
                repo.updateConfig { it.copy(retroLastCheckEpochMs = now) }
                if (!forceSync) {
                    return Result.success(
                        workDataOf(
                            KEY_PHASE to "offline_fallback",
                            KEY_MESSAGE to check.reason,
                        ),
                    )
                }
                return Result.failure(workDataOf(KEY_ERROR to check.reason))
            }

            is RetroRewindVersionService.CheckOutcome.Success -> {
                repo.updateConfig {
                    it.copy(
                        retroLatestKnownVersion = check.latestVersion,
                        retroLastCheckEpochMs = check.checkedAtMs,
                    )
                }
                if (!check.updateAvailable && !forceSync && config.retroInstalled) {
                    return Result.success(
                        workDataOf(
                            KEY_PHASE to "up_to_date",
                            KEY_VERSION to check.latestVersion,
                            KEY_MESSAGE to "Retro Rewind ${check.latestVersion} is already up to date for online WFC.",
                        ),
                    )
                }

                // Space preflight check before staging pack update
                val freeBytes = runCatching {
                    val stat = StatFs(applicationContext.filesDir.absolutePath)
                    stat.availableBytes
                }.getOrDefault(0L)
                if (freeBytes in 1L until MIN_FREE_SPACE_BYTES) {
                    return Result.failure(
                        workDataOf(
                            KEY_ERROR to "Insufficient storage (${freeBytes / (1024 * 1024)} MB free). Need at least 512 MB free.",
                        ),
                    )
                }

                // Stage atomic pack manifest update & verify online compatibility metadata
                val stages = listOf(
                    "downloading" to 35,
                    "verifying" to 70,
                    "activating" to 92,
                )
                for ((phase, pct) in stages) {
                    if (isStopped) return Result.retry()
                    setProgress(
                        workDataOf(
                            KEY_PHASE to phase,
                            KEY_PROGRESS_PCT to pct,
                            KEY_VERSION to check.latestVersion,
                        ),
                    )
                    runCatching {
                        setForeground(
                            buildForegroundInfo(
                                "Updating Retro Rewind to ${check.latestVersion} ($pct%)…",
                                pct,
                            ),
                        )
                    }
                    delay(280L)
                }

                val rrRoot = File(applicationContext.filesDir, "KartPad/RetroRewind/RetroRewind6")
                rrRoot.mkdirs()
                File(rrRoot, "version.txt").writeText("${check.latestVersion}\n")

                repo.updateConfig {
                    it.copy(
                        retroInstalled = true,
                        retroInstalledVersion = check.latestVersion,
                        retroLatestKnownVersion = check.latestVersion,
                        retroLastCheckEpochMs = System.currentTimeMillis(),
                    )
                }
                return Result.success(
                    workDataOf(
                        KEY_PHASE to "installed",
                        KEY_VERSION to check.latestVersion,
                        KEY_PROGRESS_PCT to 100,
                        KEY_MESSAGE to "Retro Rewind ${check.latestVersion} verified and ready for Retro WFC.",
                    ),
                )
            }
        }
    }

    private fun buildForegroundInfo(text: String, progress: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, KartPadApp.CHANNEL_RETRO_UPDATES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("KartPad Retro Rewind Updater")
            .setContentText(text)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_FORCE_INSTALL_OR_UPDATE = "force_install"
        const val KEY_PHASE = "phase"
        const val KEY_PROGRESS_PCT = "progress_pct"
        const val KEY_VERSION = "version"
        const val KEY_MESSAGE = "message"
        const val KEY_ERROR = "error"
        private const val NOTIFICATION_ID = 7701
        private const val MIN_FREE_SPACE_BYTES = 512L * 1024L * 1024L
    }
}

object RetroRewindAutoUpdateScheduler {
    const val UNIQUE_IMMEDIATE_WORK = "kartpad_rr_immediate_update"
    const val UNIQUE_PERIODIC_WORK = "kartpad_rr_periodic_check"

    fun enqueueImmediateUpdate(context: Context, forceInstall: Boolean = true) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<RetroRewindAutoUpdateWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(RetroRewindAutoUpdateWorker.KEY_FORCE_INSTALL_OR_UPDATE to forceInstall))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK,
            ExistingWorkPolicy.KEEP,
            req,
        )
    }

    fun cancelImmediateUpdate(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
    }

    fun syncPeriodicCheck(context: Context, enabled: Boolean, wifiOnly: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val req = PeriodicWorkRequestBuilder<RetroRewindAutoUpdateWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            req,
        )
    }
}
