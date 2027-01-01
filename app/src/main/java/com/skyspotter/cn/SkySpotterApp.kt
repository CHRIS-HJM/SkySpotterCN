package com.skyspotter.cn

import android.app.Application
import com.skyspotter.cn.data.RadarRepository
import com.skyspotter.cn.data.RareForecastRepository
import com.skyspotter.cn.data.SettingsStore
import com.skyspotter.cn.notification.AlertNotifier
import com.skyspotter.cn.notification.ForecastCheckWorker
import com.skyspotter.cn.notification.SoundManager
import org.osmdroid.config.Configuration
import java.io.File

class SkySpotterApp : Application() {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var soundManager: SoundManager
        private set
    lateinit var alertNotifier: AlertNotifier
        private set
    lateinit var repository: RadarRepository
        private set
    lateinit var forecastRepository: RareForecastRepository
        private set

    override fun onCreate() {
        super.onCreate()

        // Configure osmdroid tile cache cleanly inside app cache dir
        val osmdroidConfig = Configuration.getInstance()
        osmdroidConfig.userAgentValue = "SkySpotterCN/1.1 (Android)"
        osmdroidConfig.osmdroidBasePath = File(cacheDir, "osmdroid")
        osmdroidConfig.osmdroidTileCache = File(cacheDir, "osmdroid/tiles")

        settingsStore = SettingsStore(this)
        soundManager = SoundManager(this)
        alertNotifier = AlertNotifier(this, soundManager)
        repository = RadarRepository(this, settingsStore, alertNotifier)
        forecastRepository = RareForecastRepository(settingsStore, alertNotifier)

        // Periodically check upcoming rare arrivals in the background
        ForecastCheckWorker.schedule(this)
    }
}
