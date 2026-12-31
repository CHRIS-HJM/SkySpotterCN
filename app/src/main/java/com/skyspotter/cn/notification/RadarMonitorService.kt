package com.skyspotter.cn.notification

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.skyspotter.cn.SkySpotterApp
import com.skyspotter.cn.model.AirportCatalog

class RadarMonitorService : Service() {

    companion object {
        const val ACTION_START = "com.skyspotter.cn.action.START"
        const val ACTION_CYCLE_NEXT = "com.skyspotter.cn.action.CYCLE_NEXT"
        const val ACTION_STOP_SERVICE = "com.skyspotter.cn.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, RadarMonitorService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RadarMonitorService::class.java)
            context.stopService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SkySpotterApp
        val repo = app.repository
        val settings = repo.settingsStore.settings.value

        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                repo.settingsStore.update { it.copy(backgroundLockScreenCard = false) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CYCLE_NEXT -> {
                repo.cycleLockScreenAircraft()
            }
        }

        val airport = AirportCatalog.byIata(settings.selectedAirportIata)
        val notification = repo.notifier.buildLockScreenNotification(repo.state.value, settings, airport)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                AlertNotifier.NOTIFICATION_ID_LOCKSCREEN,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(AlertNotifier.NOTIFICATION_ID_LOCKSCREEN, notification)
        }

        repo.ensurePollingStarted()
        return START_STICKY
    }
}
