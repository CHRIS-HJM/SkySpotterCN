package com.skyspotter.cn.notification

import android.content.Context
import androidx.work.*
import com.skyspotter.cn.SkySpotterApp
import java.util.concurrent.TimeUnit

class ForecastCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SkySpotterApp ?: return Result.success()
        val settings = app.settingsStore.settings.value
        if (!settings.alertsEnabled || !settings.forecastAlertsEnabled) {
            return Result.success()
        }
        return try {
            app.forecastRepository.refreshForecasts(triggerNotifications = true)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "skyspotter_rare_forecast_periodic"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ForecastCheckWorker>(4, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
