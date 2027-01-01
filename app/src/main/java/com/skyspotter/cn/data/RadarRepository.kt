package com.skyspotter.cn.data

import android.content.Context
import com.skyspotter.cn.model.*
import com.skyspotter.cn.notification.AlertNotifier
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.concurrent.atomic.AtomicLong

data class RadarUiState(
    val aircraft: List<Aircraft> = emptyList(),
    val trails: Map<String, List<TrailPoint>> = emptyMap(),
    val selectedHex: String? = null,
    val lockScreenTrackedHex: String? = null,
    val userLat: Double? = null,
    val userLon: Double? = null,
    val isRefreshing: Boolean = false,
    val dataSourceLabel: String = "连接中...",
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
) {
    val selectedAircraft: Aircraft?
        get() = selectedHex?.let { h -> aircraft.firstOrNull { it.hex == h } }

    val lockScreenAircraft: Aircraft?
        get() = lockScreenTrackedHex?.let { h -> aircraft.firstOrNull { it.hex == h } }
            ?: aircraft.firstOrNull { it.rarity.isWatchedMatch }
            ?: aircraft.filter { it.isApproachingFocus && it.rarity.tier.rank >= RarityTier.RARE.rank }
                .minByOrNull { it.etaMinutesToFocus ?: 9999 }
            ?: aircraft.firstOrNull { it.isAtFocusAirport && it.rarity.tier.rank >= RarityTier.RARE.rank }
            ?: aircraft.firstOrNull { it.rarity.tier.rank >= RarityTier.EPIC.rank }
}

class RadarRepository(
    private val context: Context,
    val settingsStore: SettingsStore,
    val notifier: AlertNotifier
) {
    private val client = AdsbClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(RadarUiState())
    val state: StateFlow<RadarUiState> = _state.asStateFlow()

    // Deduplicate alerts: hex -> last alerted timestamp
    private val alertedTimestamps = HashMap<String, Long>()
    private var pollingJob: Job? = null
    private var activeRefreshJob: Job? = null
    private val requestGeneration = AtomicLong(0L)
    private var lastFocusKey: String = ""

    fun ensurePollingStarted() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                triggerRefresh(resetIfFocusChanged = false)
                val intervalMs = if (settingsStore.settings.value.demoSimulationMode) 2500L else 6000L
                delay(intervalMs)
            }
        }
    }

    fun updateUserLocation(lat: Double, lon: Double) {
        _state.update { it.copy(userLat = lat, userLon = lon) }
    }

    fun selectAircraft(hex: String?) {
        _state.update { it.copy(selectedHex = hex) }
    }

    fun pinToLockScreen(hex: String?) {
        _state.update { it.copy(lockScreenTrackedHex = hex) }
        val settings = settingsStore.settings.value
        val airport = AirportCatalog.byIata(settings.selectedAirportIata)
        notifier.updateLockScreenCard(_state.value, settings, airport)
    }

    fun cycleLockScreenAircraft() {
        val rareList = _state.value.aircraft.filter { it.rarity.tier.rank >= RarityTier.RARE.rank }
        if (rareList.isEmpty()) return
        val currentHex = _state.value.lockScreenAircraft?.hex
        val idx = rareList.indexOfFirst { it.hex == currentHex }
        val next = rareList[(idx + 1) % rareList.size]
        pinToLockScreen(next.hex)
    }

    fun toggleWatchIdentifier(identifier: String) {
        val clean = identifier.trim().uppercase()
        if (clean.isBlank()) return
        settingsStore.update { s ->
            val next = s.watchedIdentifiers.toMutableSet()
            if (clean in next) next.remove(clean) else next.add(clean)
            s.copy(watchedIdentifiers = next)
        }
        reapplyRarityLocally()
    }

    /**
     * Instantly re-evaluates rarity & sorting for all currently displayed aircraft in memory
     * whenever the user edits custom rarity weights or watchlist — zero network wait.
     */
    fun reapplyRarityLocally() {
        val settings = settingsStore.settings.value
        val airport = AirportCatalog.byIata(settings.selectedAirportIata)
        _state.update { cur ->
            if (cur.aircraft.isEmpty()) return@update cur
            val updated = cur.aircraft.map { ac ->
                val isMilOrGov = ac.role == AircraftRole.MILITARY || ac.role == AircraftRole.GOVERNMENT_VIP
                val newRarity = RarityDatabase.assess(
                    registration = ac.registration,
                    typeCode = ac.typeCode,
                    callsign = ac.callsign,
                    watchedIdentifiers = settings.watchedIdentifiers,
                    role = ac.role,
                    isMilitaryOrGov = isMilOrGov,
                    customRarityOverrides = settings.customRarityOverrides
                )
                ac.copy(rarity = newRarity)
            }.sortedWith(
                compareByDescending<Aircraft> { it.rarity.tier.rank }
                    .thenBy { if (it.isAtFocusAirport) 0 else if (it.isApproachingFocus) 1 else 2 }
                    .thenBy { it.etaMinutesToFocus ?: 9999 }
                    .thenBy { it.distanceToFocusKm }
            )
            cur.copy(aircraft = updated)
        }
        if (settings.backgroundLockScreenCard) {
            notifier.updateLockScreenCard(_state.value, settings, airport)
        }
    }

    /**
     * Immediately cancels any in-flight request for a previous airport/focus and launches a fresh fetch.
     * Guarantees an older airport's slower network response can NEVER overwrite a newly selected airport.
     */
    fun triggerRefresh(resetIfFocusChanged: Boolean = true) {
        val settings = settingsStore.settings.value
        val focusKey = "${settings.focusMode.name}:${settings.selectedAirportIata}:${settings.demoSimulationMode}"
        val focusChanged = focusKey != lastFocusKey
        if (focusChanged) {
            lastFocusKey = focusKey
            if (resetIfFocusChanged) {
                _state.update {
                    it.copy(
                        aircraft = emptyList(),
                        trails = emptyMap(),
                        selectedHex = null,
                        isRefreshing = true,
                        dataSourceLabel = "加载中...",
                        errorMessage = null
                    )
                }
            }
        }

        // Cancel superseded in-flight fetch immediately so airport switching feels instant
        activeRefreshJob?.cancel()
        val gen = requestGeneration.incrementAndGet()
        activeRefreshJob = scope.launch {
            executeRefresh(gen)
        }
    }

    suspend fun refreshNow() {
        triggerRefresh(resetIfFocusChanged = true)
        activeRefreshJob?.join()
    }

    private suspend fun executeRefresh(generation: Long) {
        val settings = settingsStore.settings.value
        val airport = AirportCatalog.byIata(settings.selectedAirportIata)
        val centerLat = if (settings.focusMode == RadarFocusMode.NEARBY && _state.value.userLat != null) {
            _state.value.userLat!!
        } else {
            airport.lat
        }
        val centerLon = if (settings.focusMode == RadarFocusMode.NEARBY && _state.value.userLon != null) {
            _state.value.userLon!!
        } else {
            airport.lon
        }

        _state.update { it.copy(isRefreshing = true) }

        val res = client.fetchAircraft(
            centerLat = centerLat,
            centerLon = centerLon,
            focusAirport = airport,
            watchedIdentifiers = settings.watchedIdentifiers,
            customRarityOverrides = settings.customRarityOverrides,
            demoSimulation = settings.demoSimulationMode,
            customEndpoint = settings.customAdsbEndpoint
        )

        // Discard stale response if user switched airport or triggered a newer refresh while in-flight
        if (generation != requestGeneration.get()) return

        val now = System.currentTimeMillis()
        val updatedTrails = _state.value.trails.toMutableMap()
        val activeHexes = res.aircraft.map { it.hex }.toSet()
        updatedTrails.keys.retainAll(activeHexes)
        for (ac in res.aircraft) {
            if (ac.onGround) {
                updatedTrails.remove(ac.hex)
                continue
            }
            val list = updatedTrails[ac.hex]?.toMutableList() ?: mutableListOf()
            val last = list.lastOrNull()
            if (last == null || CoordTransform.distanceKm(last.lat, last.lon, ac.lat, ac.lon) > 0.3) {
                list.add(TrailPoint(ac.lat, ac.lon))
                if (list.size > 20) list.removeAt(0)
            }
            updatedTrails[ac.hex] = list
        }

        _state.update {
            it.copy(
                aircraft = res.aircraft,
                trails = updatedTrails,
                isRefreshing = false,
                dataSourceLabel = res.sourceLabel,
                errorMessage = res.errorMessage,
                lastUpdatedMs = now
            )
        }

        if (settings.alertsEnabled) {
            checkAndTriggerAlerts(res.aircraft, settings, airport, now)
        }

        if (settings.backgroundLockScreenCard) {
            notifier.updateLockScreenCard(_state.value, settings, airport)
        }
    }

    private fun checkAndTriggerAlerts(
        aircraft: List<Aircraft>,
        settings: AppSettings,
        airport: Airport,
        now: Long
    ) {
        val cooldownMs = 45 * 60 * 1000L
        for (ac in aircraft) {
            if (ac.rarity.tier.rank < settings.minAlertTier.rank && !ac.rarity.isWatchedMatch) continue
            val lastAlert = alertedTimestamps[ac.hex] ?: 0L
            if (now - lastAlert < cooldownMs) continue

            val nearOverhead = !ac.onGround && ac.distanceToFocusKm <= settings.nearbyAlertRadiusKm
            val arrivingSoon = ac.isApproachingFocus &&
                (ac.etaMinutesToFocus ?: 999) <= settings.arrivalAlertEtaMinutes

            if (nearOverhead || arrivingSoon) {
                alertedTimestamps[ac.hex] = now
                notifier.sendRarityAlert(ac, settings, airport, arrivingSoon)
            }
        }
    }
}
