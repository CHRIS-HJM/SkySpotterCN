package com.skyspotter.cn.data

import android.content.Context
import android.content.SharedPreferences
import com.skyspotter.cn.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("skyspotter_settings_v1", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        save(updated)
    }

    private fun load(): AppSettings {
        val labelsJson = prefs.getString("custom_sound_labels", "{}") ?: "{}"
        val labelsMap = mutableMapOf<String, String>()
        runCatching {
            val obj = JSONObject(labelsJson)
            obj.keys().forEach { k -> labelsMap[k] = obj.optString(k, "") }
        }
        return AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.DARK.name)!!)
            }.getOrDefault(ThemeMode.DARK),
            mapSource = runCatching {
                MapSourceType.valueOf(prefs.getString("map_source", MapSourceType.MINIMAL.name)!!)
            }.getOrDefault(MapSourceType.MINIMAL),
            customTileUrl = prefs.getString("custom_tile_url", "") ?: "",
            customTileUsesGcj02 = prefs.getBoolean("custom_tile_gcj02", false),
            focusMode = runCatching {
                RadarFocusMode.valueOf(prefs.getString("focus_mode", RadarFocusMode.AIRPORT.name)!!)
            }.getOrDefault(RadarFocusMode.AIRPORT),
            selectedAirportIata = prefs.getString("selected_airport", "PVG") ?: "PVG",
            favoriteAirports = prefs.getStringSet("favorite_airports", setOf("PVG", "PEK", "CAN", "TFU", "HKG"))
                ?.toSet() ?: setOf("PVG", "PEK", "CAN", "TFU", "HKG"),
            minDisplayTier = runCatching {
                RarityTier.valueOf(prefs.getString("min_display_tier", RarityTier.COMMON.name)!!)
            }.getOrDefault(RarityTier.COMMON),
            hideCommonAircraft = prefs.getBoolean("hide_common", false),
            showAircraftLabels = prefs.getBoolean("show_labels", true),
            showFlightTrails = prefs.getBoolean("show_trails", true),
            showRunwayLines = prefs.getBoolean("show_runways", true),
            showRangeRings = prefs.getBoolean("show_rings", true),
            arrivalsOnlyFilter = prefs.getBoolean("arrivals_only", false),
            backgroundLockScreenCard = prefs.getBoolean("bg_lockscreen_card", true),
            alertsEnabled = prefs.getBoolean("alerts_enabled", true),
            minAlertTier = runCatching {
                RarityTier.valueOf(prefs.getString("min_alert_tier", RarityTier.EPIC.name)!!)
            }.getOrDefault(RarityTier.EPIC),
            nearbyAlertRadiusKm = prefs.getInt("nearby_radius_km", 30),
            arrivalAlertEtaMinutes = prefs.getInt("arrival_eta_min", 25),
            legendarySoundUri = prefs.getString("sound_legendary", BuiltinSound.CABIN_CHIME.id)
                ?: BuiltinSound.CABIN_CHIME.id,
            epicSoundUri = prefs.getString("sound_epic", BuiltinSound.RADAR_PING.id)
                ?: BuiltinSound.RADAR_PING.id,
            rareSoundUri = prefs.getString("sound_rare", BuiltinSound.GLASS_DROP.id)
                ?: BuiltinSound.GLASS_DROP.id,
            customSoundLabels = labelsMap,
            watchedIdentifiers = prefs.getStringSet("watched_ids", setOf("B-919A", "B-2002", "B-2006"))
                ?.toSet() ?: setOf("B-919A", "B-2002", "B-2006"),
            demoSimulationMode = prefs.getBoolean("demo_sim", false),
            customAdsbEndpoint = prefs.getString("custom_adsb_url", "") ?: ""
        )
    }

    private fun save(s: AppSettings) {
        val labelsObj = JSONObject()
        s.customSoundLabels.forEach { (k, v) -> labelsObj.put(k, v) }
        prefs.edit()
            .putString("theme_mode", s.themeMode.name)
            .putString("map_source", s.mapSource.name)
            .putString("custom_tile_url", s.customTileUrl)
            .putBoolean("custom_tile_gcj02", s.customTileUsesGcj02)
            .putString("focus_mode", s.focusMode.name)
            .putString("selected_airport", s.selectedAirportIata)
            .putStringSet("favorite_airports", s.favoriteAirports)
            .putString("min_display_tier", s.minDisplayTier.name)
            .putBoolean("hide_common", s.hideCommonAircraft)
            .putBoolean("show_labels", s.showAircraftLabels)
            .putBoolean("show_trails", s.showFlightTrails)
            .putBoolean("show_runways", s.showRunwayLines)
            .putBoolean("show_rings", s.showRangeRings)
            .putBoolean("arrivals_only", s.arrivalsOnlyFilter)
            .putBoolean("bg_lockscreen_card", s.backgroundLockScreenCard)
            .putBoolean("alerts_enabled", s.alertsEnabled)
            .putString("min_alert_tier", s.minAlertTier.name)
            .putInt("nearby_radius_km", s.nearbyAlertRadiusKm)
            .putInt("arrival_eta_min", s.arrivalAlertEtaMinutes)
            .putString("sound_legendary", s.legendarySoundUri)
            .putString("sound_epic", s.epicSoundUri)
            .putString("sound_rare", s.rareSoundUri)
            .putString("custom_sound_labels", labelsObj.toString())
            .putStringSet("watched_ids", s.watchedIdentifiers)
            .putBoolean("demo_sim", s.demoSimulationMode)
            .putString("custom_adsb_url", s.customAdsbEndpoint)
            .apply()
    }
}
