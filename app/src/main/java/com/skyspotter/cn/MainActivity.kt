package com.skyspotter.cn

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.skyspotter.cn.data.AppReleaseInfo
import com.skyspotter.cn.data.AppUpdater
import com.skyspotter.cn.data.UpdateCheckResult
import com.skyspotter.cn.model.AirportCatalog
import com.skyspotter.cn.model.RarityOverrideKey
import com.skyspotter.cn.model.RarityRoleScope
import com.skyspotter.cn.model.RarityTier
import com.skyspotter.cn.model.ThemeMode
import com.skyspotter.cn.notification.AlertNotifier
import com.skyspotter.cn.notification.RadarMonitorService
import com.skyspotter.cn.ui.screens.MainRadarScreen
import com.skyspotter.cn.ui.theme.SkySpotterTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingSoundPickTier: RarityTier? = null
    private val openForecastRequested = mutableStateOf(false)
    private val availableUpdateState = mutableStateOf<AppReleaseInfo?>(null)
    private val showUpdateDialogState = mutableStateOf<AppReleaseInfo?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val app = application as SkySpotterApp
        if (granted && app.settingsStore.settings.value.backgroundLockScreenCard) {
            RadarMonitorService.start(this)
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            fetchLastKnownLocation()
        }
    }

    private val audioPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val tier = pendingSoundPickTier ?: return@registerForActivityResult
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val app = application as SkySpotterApp
            val displayName = app.soundManager.queryDisplayName(uri)
            val uriStr = uri.toString()
            app.settingsStore.update { s ->
                val labels = s.customSoundLabels.toMutableMap().apply { put(uriStr, displayName) }
                when (tier) {
                    RarityTier.MYTHIC -> s.copy(mythicSoundUri = uriStr, customSoundLabels = labels)
                    RarityTier.LEGENDARY -> s.copy(legendarySoundUri = uriStr, customSoundLabels = labels)
                    RarityTier.EPIC -> s.copy(epicSoundUri = uriStr, customSoundLabels = labels)
                    else -> s.copy(rareSoundUri = uriStr, customSoundLabels = labels)
                }
            }
            app.soundManager.preview(uriStr)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as SkySpotterApp
        val repo = app.repository
        val forecastRepo = app.forecastRepository

        repo.ensurePollingStarted()
        lifecycleScope.launch { forecastRepo.refreshForecasts(triggerNotifications = true) }
        if (app.settingsStore.settings.value.autoCheckUpdates) {
            lifecycleScope.launch {
                val res = AppUpdater.checkForUpdate(this@MainActivity)
                if (res is UpdateCheckResult.UpdateAvailable) {
                    availableUpdateState.value = res.release
                    val skipped = app.settingsStore.settings.value.skippedUpdateVersion
                    if (skipped != res.release.versionName) {
                        showUpdateDialogState.value = res.release
                    }
                }
            }
        }
        handleIntentFocus(intent)
        requestNotificationPermissionIfNeeded()
        if (app.settingsStore.settings.value.backgroundLockScreenCard) {
            RadarMonitorService.start(this)
        }
        fetchLastKnownLocation()

        setContent {
            val settings by app.settingsStore.settings.collectAsStateWithLifecycle()
            val uiState by repo.state.collectAsStateWithLifecycle()
            val forecastState by forecastRepo.state.collectAsStateWithLifecycle()
            val shouldOpenForecast by openForecastRequested
            val availableUpdate by availableUpdateState
            val activeUpdateDialog by showUpdateDialogState

            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> systemDark
            }

            SideEffect {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            SkySpotterTheme(themeMode = settings.themeMode) {
                MainRadarScreen(
                    uiState = uiState,
                    forecastState = forecastState,
                    settings = settings,
                    soundManager = app.soundManager,
                    availableUpdate = availableUpdate,
                    activeUpdateDialog = activeUpdateDialog,
                    onOpenUpdateDialog = { release ->
                        availableUpdateState.value = release
                        showUpdateDialogState.value = release
                    },
                    onDismissUpdateDialog = { showUpdateDialogState.value = null },
                    onSkipUpdateVersion = { ver ->
                        app.settingsStore.update { it.copy(skippedUpdateVersion = ver) }
                    },
                    initialOpenForecast = shouldOpenForecast,
                    onConsumeOpenForecast = { openForecastRequested.value = false },
                    onUpdateSettings = { transform -> app.settingsStore.update(transform) },
                    onSetRarityOverride = { typeCode, scope, tier ->
                        val key = RarityOverrideKey.of(typeCode, scope)
                        app.settingsStore.update { s ->
                            val next = s.customRarityOverrides.toMutableMap()
                            if (tier == null) next.remove(key) else next[key] = tier
                            s.copy(customRarityOverrides = next)
                        }
                        repo.reapplyRarityLocally()
                    },
                    onClearAllRarityOverrides = {
                        app.settingsStore.update { it.copy(customRarityOverrides = emptyMap()) }
                        repo.reapplyRarityLocally()
                    },
                    onSelectAircraft = { hex -> repo.selectAircraft(hex) },
                    onPinLockScreen = { hex -> repo.pinToLockScreen(hex) },
                    onToggleWatch = { id -> repo.toggleWatchIdentifier(id) },
                    onToggleBackgroundCard = { enable ->
                        app.settingsStore.update { it.copy(backgroundLockScreenCard = enable) }
                        if (enable) {
                            requestNotificationPermissionIfNeeded()
                            RadarMonitorService.start(this)
                        } else {
                            RadarMonitorService.stop(this)
                        }
                    },
                    onPickCustomAudioForTier = { tier ->
                        pendingSoundPickTier = tier
                        audioPickerLauncher.launch(arrayOf("audio/*"))
                    },
                    onSendTestAlert = { tier ->
                        requestNotificationPermissionIfNeeded()
                        val airport = AirportCatalog.byIata(settings.selectedAirportIata)
                        app.alertNotifier.sendTestAlert(tier, settings, airport)
                    },
                    onSendTestForecastAlert = {
                        requestNotificationPermissionIfNeeded()
                        app.alertNotifier.sendTestForecastAlert(settings)
                    },
                    onRequestLocation = { requestLocationAndFetch() },
                    onRefreshNow = {
                        repo.triggerRefresh(resetIfFocusChanged = true)
                    },
                    onRefreshForecasts = {
                        lifecycleScope.launch { forecastRepo.refreshForecasts(triggerNotifications = true) }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentFocus(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        (application as SkySpotterApp).soundManager.stopPreview()
    }

    private fun handleIntentFocus(intent: Intent?) {
        if (intent?.getBooleanExtra(AlertNotifier.EXTRA_OPEN_FORECAST, false) == true) {
            openForecastRequested.value = true
        }
        val hex = intent?.getStringExtra(AlertNotifier.EXTRA_FOCUS_HEX) ?: return
        (application as SkySpotterApp).repository.selectAircraft(hex)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun requestLocationAndFetch() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            fetchLastKnownLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun fetchLastKnownLocation() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return

        runCatching {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            val best = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (best != null) {
                (application as SkySpotterApp).repository.updateUserLocation(best.latitude, best.longitude)
            }
        }
    }
}
