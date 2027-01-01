package com.skyspotter.cn.data

import com.skyspotter.cn.model.RareForecastItem
import com.skyspotter.cn.model.RarityTier
import com.skyspotter.cn.notification.AlertNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ForecastUiState(
    val items: List<RareForecastItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val activeSources: List<String> = emptyList(),
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
) {
    fun upcomingMatchedCount(leadDays: Int): Int = items.count { item ->
        (item.matchesFollowedAirport || item.matchesWatchedAircraft) &&
            (item.daysUntilArrival == null || item.daysUntilArrival in 0..leadDays)
    }
}

class RareForecastRepository(
    private val settingsStore: SettingsStore,
    private val notifier: AlertNotifier
) {
    private val client = RareForecastClient()

    private val _state = MutableStateFlow(ForecastUiState())
    val state: StateFlow<ForecastUiState> = _state.asStateFlow()

    suspend fun refreshForecasts(triggerNotifications: Boolean = true) {
        val settings = settingsStore.settings.value
        _state.update { it.copy(isRefreshing = true, errorMessage = null) }

        val res = client.fetchForecasts(settings)
        val now = System.currentTimeMillis()
        _state.update {
            it.copy(
                items = res.items,
                isRefreshing = false,
                activeSources = res.activeSources,
                errorMessage = res.errorMessage,
                lastUpdatedMs = now
            )
        }

        if (triggerNotifications && settings.alertsEnabled && settings.forecastAlertsEnabled) {
            val notified = settingsStore.getNotifiedForecastIds()
            var sentThisRound = 0
            for (item in res.items) {
                if (item.isSimulated) continue
                if (item.id in notified) continue

                val relevant = item.matchesFollowedAirport || item.matchesWatchedAircraft
                val withinWindow = item.daysUntilArrival != null && item.daysUntilArrival in 0..settings.forecastLeadDays
                val meetsTier = item.matchesWatchedAircraft || item.rarityTier.rank >= RarityTier.RARE.rank

                if (relevant && withinWindow && meetsTier) {
                    notifier.sendForecastAdvanceAlert(item, settings)
                    settingsStore.markForecastNotified(item.id)
                    sentThisRound++
                    if (sentThisRound >= 3) break // Avoid notification spam in one refresh
                }
            }
        }
    }
}
