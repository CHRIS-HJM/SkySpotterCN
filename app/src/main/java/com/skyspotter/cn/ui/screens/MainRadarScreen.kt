package com.skyspotter.cn.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.data.AppReleaseInfo
import com.skyspotter.cn.data.AppUpdater
import com.skyspotter.cn.data.CoordTransform
import com.skyspotter.cn.data.ForecastUiState
import com.skyspotter.cn.data.RadarUiState
import com.skyspotter.cn.model.*
import com.skyspotter.cn.notification.SoundManager
import com.skyspotter.cn.ui.components.*
import com.skyspotter.cn.ui.theme.LocalApplePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainRadarScreen(
    uiState: RadarUiState,
    forecastState: ForecastUiState,
    settings: AppSettings,
    soundManager: SoundManager,
    availableUpdate: AppReleaseInfo?,
    activeUpdateDialog: AppReleaseInfo?,
    onOpenUpdateDialog: (AppReleaseInfo) -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onSkipUpdateVersion: (String) -> Unit,
    initialOpenForecast: Boolean,
    onConsumeOpenForecast: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSetRarityOverride: (typeCode: String, scope: RarityRoleScope, tier: RarityTier?) -> Unit,
    onClearAllRarityOverrides: () -> Unit,
    onSelectAircraft: (String?) -> Unit,
    onPinLockScreen: (String?) -> Unit,
    onToggleWatch: (String) -> Unit,
    onToggleBackgroundCard: (Boolean) -> Unit,
    onPickCustomAudioForTier: (RarityTier) -> Unit,
    onSendTestAlert: (RarityTier) -> Unit,
    onSendTestForecastAlert: () -> Unit,
    onRequestLocation: () -> Unit,
    onRefreshNow: () -> Unit,
    onRefreshForecasts: () -> Unit
) {
    val palette = LocalApplePalette.current
    val focusAirport = remember(settings.selectedAirportIata) {
        AirportCatalog.byIata(settings.selectedAirportIata)
    }

    var showAirportSheet by remember { mutableStateOf(false) }
    var showForecastSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showWeightManagerSheet by remember { mutableStateOf(false) }
    var weightDialogAircraft by remember { mutableStateOf<Aircraft?>(null) }
    var showQuickFilter by remember { mutableStateOf(false) }
    var arrivalsExpanded by remember { mutableStateOf(false) }
    var cameraCommand by remember { mutableStateOf<CameraCommand?>(null) }

    LaunchedEffect(initialOpenForecast) {
        if (initialOpenForecast) {
            showForecastSheet = true
            onConsumeOpenForecast()
        }
    }

    val upcomingMatchCount = remember(forecastState.items, settings.forecastLeadDays) {
        forecastState.upcomingMatchedCount(settings.forecastLeadDays)
    }

    // Filter displayed aircraft according to user toggles
    val visibleAircraft = remember(uiState.aircraft, settings) {
        uiState.aircraft.filter { ac ->
            val passCommon = !settings.hideCommonAircraft || ac.rarity.tier != RarityTier.COMMON
            val passMinTier = ac.rarity.tier.rank >= settings.minDisplayTier.rank
            val passArrival = !settings.arrivalsOnlyFilter || ac.isApproachingFocus
            passCommon && passMinTier && passArrival
        }
    }

    // Rare aircraft at focus airport (parked/taxiing/takeoff) + rare approaching/nearby
    val rareArrivals = remember(uiState.aircraft) {
        uiState.aircraft
            .filter {
                it.rarity.tier.rank >= RarityTier.RARE.rank &&
                    (it.isAtFocusAirport || it.isApproachingFocus || it.distanceToFocusKm < 160.0)
            }
            .sortedWith(
                compareBy<Aircraft> {
                    when {
                        it.isAtFocusAirport -> 0
                        it.isApproachingFocus -> 1
                        else -> 2
                    }
                }
                    .thenBy { it.etaMinutesToFocus ?: 9999 }
                    .thenByDescending { it.rarity.tier.rank }
                    .thenBy { it.distanceToFocusKm }
            )
    }

    val selectedAircraft = uiState.selectedAircraft

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // 1. Full-screen Minimalist Radar Map
        RadarMapView(
            modifier = Modifier.fillMaxSize(),
            isDark = palette.isDark,
            settings = settings,
            focusAirport = focusAirport,
            userLat = uiState.userLat,
            userLon = uiState.userLon,
            aircraft = visibleAircraft,
            trails = uiState.trails,
            selectedHex = uiState.selectedHex,
            cameraCommand = cameraCommand,
            onSelectAircraft = { hex ->
                onSelectAircraft(hex)
                if (hex != null) arrivalsExpanded = false
            }
        )

        // 2. Top Floating Apple Pill Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Focus switcher pill (Airport Radar / Nearby)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(palette.surfaceTranslucent)
                        .border(0.5.dp, palette.hairline, CircleShape)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Airport selector button
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(
                                if (settings.focusMode == RadarFocusMode.AIRPORT) palette.surfaceElevated else Color.Transparent
                            )
                            .clickable {
                                if (settings.focusMode != RadarFocusMode.AIRPORT) {
                                    onUpdateSettings { it.copy(focusMode = RadarFocusMode.AIRPORT) }
                                    cameraCommand = CameraCommand(System.currentTimeMillis(), focusAirport.lat, focusAirport.lon, 9.2)
                                    onRefreshNow()
                                } else {
                                    showAirportSheet = true
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "${focusAirport.nameCn} ${focusAirport.iata}",
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "切换机场",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Nearby button
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (settings.focusMode == RadarFocusMode.NEARBY) palette.surfaceElevated else Color.Transparent
                            )
                            .clickable {
                                onUpdateSettings { it.copy(focusMode = RadarFocusMode.NEARBY) }
                                onRequestLocation()
                                if (uiState.userLat != null && uiState.userLon != null) {
                                    cameraCommand = CameraCommand(System.currentTimeMillis(), uiState.userLat, uiState.userLon, 9.5)
                                }
                                onRefreshNow()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NearMe,
                            contentDescription = "附近",
                            tint = if (settings.focusMode == RadarFocusMode.NEARBY) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "附近",
                            color = if (settings.focusMode == RadarFocusMode.NEARBY) palette.textPrimary else palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (settings.focusMode == RadarFocusMode.NEARBY) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Planned Rare Arrivals & Follow Manager button (with subtle match indicator dot)
                Box {
                    FloatingCircleButton(
                        onClick = { showForecastSheet = true },
                        isActive = upcomingMatchCount > 0
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.EventNote,
                            contentDescription = "稀有预告与关注",
                            tint = if (upcomingMatchCount > 0) palette.legendary else palette.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (upcomingMatchCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.legendary)
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Quick Rarity Filter button
                FloatingCircleButton(
                    onClick = { showQuickFilter = !showQuickFilter },
                    isActive = showQuickFilter || settings.hideCommonAircraft || settings.minDisplayTier != RarityTier.COMMON
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = "稀有度筛选",
                        tint = if (showQuickFilter || settings.hideCommonAircraft || settings.minDisplayTier != RarityTier.COMMON) palette.accent else palette.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Settings & Switches button (with subtle update dot if a new version is available)
                Box {
                    FloatingCircleButton(
                        onClick = { showSettingsSheet = true },
                        isActive = availableUpdate != null
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "开关与设置",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (availableUpdate != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                    }
                }
            }

            // Status bar pill + color legend
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.surfaceTranslucent)
                    .border(0.5.dp, palette.hairline, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                uiState.errorMessage != null -> palette.destructive
                                settings.demoSimulationMode -> palette.legendary
                                else -> palette.switchOn
                            }
                        )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        uiState.errorMessage != null -> "数据暂不可用"
                        settings.demoSimulationMode -> "演练 · ${visibleAircraft.size}架"
                        else -> "${uiState.dataSourceLabel} · ${visibleAircraft.size}架"
                    },
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(10.dp))
                LegendDot(palette.mythic, "红")
                Spacer(Modifier.width(6.dp))
                LegendDot(palette.legendary, "金")
                Spacer(Modifier.width(6.dp))
                LegendDot(palette.epic, "紫")
                Spacer(Modifier.width(6.dp))
                LegendDot(palette.rare, "蓝")
            }

            // Inline Quick Rarity Filter Popover
            AnimatedVisibility(visible = showQuickFilter, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceTranslucent)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val options = listOf(
                        RarityTier.COMMON to "全部",
                        RarityTier.RARE to "蓝+",
                        RarityTier.EPIC to "紫+",
                        RarityTier.LEGENDARY to "金+",
                        RarityTier.MYTHIC to "仅红"
                    )
                    options.forEach { (tier, label) ->
                        val active = settings.minDisplayTier == tier && (!settings.hideCommonAircraft || tier != RarityTier.COMMON)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (active) palette.colorFor(tier).copy(alpha = 0.2f) else Color.Transparent
                                )
                                .border(
                                    0.5.dp,
                                    if (active) palette.colorFor(tier) else Color.Transparent,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    onUpdateSettings {
                                        it.copy(
                                            minDisplayTier = tier,
                                            hideCommonAircraft = tier != RarityTier.COMMON
                                        )
                                    }
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.colorFor(tier) else palette.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 3. Floating Right-side Minimal Controls (Recenter / Refresh / Quick Theme)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FloatingCircleButton(
                onClick = {
                    val lat = if (settings.focusMode == RadarFocusMode.NEARBY && uiState.userLat != null) uiState.userLat else focusAirport.lat
                    val lon = if (settings.focusMode == RadarFocusMode.NEARBY && uiState.userLon != null) uiState.userLon else focusAirport.lon
                    cameraCommand = CameraCommand(System.currentTimeMillis(), lat, lon, 9.2)
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = "回到中心",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            FloatingCircleButton(onClick = onRefreshNow) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "立即刷新",
                    tint = if (uiState.isRefreshing) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            FloatingCircleButton(
                onClick = {
                    onUpdateSettings {
                        it.copy(themeMode = if (palette.isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                    }
                }
            ) {
                Icon(
                    imageVector = if (palette.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "切换浅色或纯黑",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 4. Bottom Area: Selected Aircraft Compact Card + Collapsible Airport Rare Arrival Board
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Selected Aircraft Compact Detail Card
            AnimatedVisibility(
                visible = selectedAircraft != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                selectedAircraft?.let { ac ->
                    SelectedAircraftCard(
                        aircraft = ac,
                        focusAirport = focusAirport,
                        showOnlinePhoto = settings.showOnlineAircraftPhotos,
                        isPinnedOnLockScreen = uiState.lockScreenAircraft?.hex == ac.hex && settings.backgroundLockScreenCard,
                        onClose = { onSelectAircraft(null) },
                        onToggleWatch = {
                            val key = ac.registration.ifBlank { ac.callsign }
                            onToggleWatch(key)
                        },
                        onAdjustWeight = {
                            weightDialogAircraft = ac
                        },
                        onPinToLockScreen = {
                            if (!settings.backgroundLockScreenCard) {
                                onToggleBackgroundCard(true)
                            }
                            onPinLockScreen(ac.hex)
                        }
                    )
                }
            }

            // Collapsible Airport Rare Arrival Radar Board
            AirportArrivalsDrawer(
                airport = focusAirport,
                arrivals = rareArrivals,
                showOnlinePhoto = settings.showOnlineAircraftPhotos,
                expanded = arrivalsExpanded,
                demoEnabled = settings.demoSimulationMode,
                onToggleExpand = { arrivalsExpanded = !arrivalsExpanded },
                onEnableDemo = {
                    onUpdateSettings { it.copy(demoSimulationMode = true) }
                    onRefreshNow()
                    onRefreshForecasts()
                },
                onSelectArrival = { ac ->
                    onSelectAircraft(ac.hex)
                    arrivalsExpanded = false
                    cameraCommand = CameraCommand(System.currentTimeMillis(), ac.lat, ac.lon, 9.8)
                }
            )
        }
    }

    // Airport Picker Modal Sheet
    if (showAirportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAirportSheet = false },
            containerColor = palette.groupedBackground,
            dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textTertiary) }
        ) {
            AirportPickerSheet(
                selectedIata = settings.selectedAirportIata,
                favorites = settings.favoriteAirports,
                onSelect = { ap ->
                    onUpdateSettings {
                        it.copy(
                            selectedAirportIata = ap.iata,
                            focusMode = RadarFocusMode.AIRPORT
                        )
                    }
                    cameraCommand = CameraCommand(System.currentTimeMillis(), ap.lat, ap.lon, 9.2)
                    showAirportSheet = false
                    onRefreshNow()
                },
                onToggleFavorite = { iata ->
                    onUpdateSettings { s ->
                        val next = s.favoriteAirports.toMutableSet()
                        if (iata in next) next.remove(iata) else next.add(iata)
                        s.copy(favoriteAirports = next)
                    }
                }
            )
        }
    }

    // Rare Forecast & Follow Manager Modal Sheet
    if (showForecastSheet) {
        ModalBottomSheet(
            onDismissRequest = { showForecastSheet = false },
            containerColor = palette.groupedBackground,
            dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textTertiary) }
        ) {
            ForecastSheet(
                forecastState = forecastState,
                settings = settings,
                onUpdateSettings = onUpdateSettings,
                onToggleWatch = onToggleWatch,
                onRefreshForecasts = onRefreshForecasts,
                onSendTestForecastAlert = onSendTestForecastAlert
            )
        }
    }

    // Settings & Switches Modal Sheet
    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = palette.groupedBackground,
            dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textTertiary) }
        ) {
            SettingsSheet(
                settings = settings,
                soundManager = soundManager,
                availableUpdate = availableUpdate,
                onOpenUpdateDialog = { release ->
                    showSettingsSheet = false
                    onOpenUpdateDialog(release)
                },
                onOpenWeightManager = {
                    showSettingsSheet = false
                    showWeightManagerSheet = true
                },
                onUpdate = onUpdateSettings,
                onToggleBackgroundCard = onToggleBackgroundCard,
                onPickCustomAudioForTier = onPickCustomAudioForTier,
                onSendTestAlert = onSendTestAlert,
                onRefreshNow = {
                    onRefreshNow()
                    onRefreshForecasts()
                }
            )
        }
    }

    // Custom Rarity Weight Manager Sheet
    if (showWeightManagerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showWeightManagerSheet = false },
            containerColor = palette.groupedBackground,
            dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textTertiary) }
        ) {
            RarityWeightManagerSheet(
                settings = settings,
                onSetOverride = onSetRarityOverride,
                onClearAllOverrides = onClearAllRarityOverrides
            )
        }
    }

    // Per-Aircraft Weight Adjustment & Feedback Dialog
    weightDialogAircraft?.let { target ->
        val latest = uiState.aircraft.firstOrNull { it.hex == target.hex } ?: target
        AircraftRarityWeightDialog(
            aircraft = latest,
            settings = settings,
            onSetOverride = onSetRarityOverride,
            onDismiss = { weightDialogAircraft = null }
        )
    }

    // In-App Update Modal Dialog
    if (activeUpdateDialog != null) {
        val ctx = LocalContext.current
        val currentVersion = remember(ctx) { AppUpdater.currentVersionName(ctx) }
        UpdateDialog(
            currentVersion = currentVersion,
            release = activeUpdateDialog,
            onDismiss = onDismissUpdateDialog,
            onSkipVersion = onSkipUpdateVersion
        )
    }
}

@Composable
private fun FloatingCircleButton(
    onClick: () -> Unit,
    isActive: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = LocalApplePalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(palette.surfaceTranslucent)
            .border(
                width = 0.5.dp,
                color = if (isActive) palette.accent else palette.hairline,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val palette = LocalApplePalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(3.dp))
        Text(text = label, color = palette.textSecondary, fontSize = 10.sp)
    }
}

@Composable
private fun SelectedAircraftCard(
    aircraft: Aircraft,
    focusAirport: Airport,
    showOnlinePhoto: Boolean,
    isPinnedOnLockScreen: Boolean,
    onClose: () -> Unit,
    onToggleWatch: () -> Unit,
    onAdjustWeight: () -> Unit,
    onPinToLockScreen: () -> Unit
) {
    val palette = LocalApplePalette.current
    val tierColor = palette.colorFor(aircraft.rarity.tier)
    val dirCn = CoordTransform.compassDirectionCn(aircraft.bearingFromFocusDeg)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surfaceTranslucent)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RarityBadge(aircraft.rarity.tier)
            Spacer(Modifier.width(5.dp))
            RolePill(role = aircraft.role)
            Spacer(Modifier.width(5.dp))
            StatusPill(status = aircraft.status)
            if (aircraft.rarity.isCustomWeight) {
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "已调权",
                        color = palette.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = aircraft.displayTitle,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = buildString {
                if (aircraft.airlineName.isNotBlank()) {
                    append(aircraft.airlineName)
                    append(" · ")
                }
                append(aircraft.registration.ifBlank { "-" })
                append(" · ")
                append(aircraft.callsign)
                if (aircraft.typeCode.isNotBlank()) {
                    append(" · ")
                    append(aircraft.typeCode)
                }
            },
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Dedicated Origin -> Destination Route Strip (clear Chinese airport names + IATA codes)
        Spacer(Modifier.height(9.dp))
        RouteBannerStrip(aircraft = aircraft, accentColor = tierColor)

        // Strict exact-airframe real photo ONLY (renders nothing if this specific airframe has no photo)
        ExactAircraftPhotoView(
            registration = aircraft.registration,
            hex = aircraft.hex,
            fr24Id = aircraft.fr24Id,
            enabled = showOnlinePhoto,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 9.dp),
            height = 124.dp,
            cornerRadius = 13.dp,
            compact = false
        )

        Spacer(Modifier.height(9.dp))

        // Crisp 3-column flight telemetry (Tabular Numbers)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.groupedBackground.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricBlock(
                label = if (aircraft.onGround) "当前状态" else "预计到达",
                value = when {
                    aircraft.onGround -> aircraft.status.label
                    aircraft.etaMinutesToFocus != null -> "${aircraft.etaMinutesToFocus} 分钟"
                    else -> aircraft.status.label
                },
                valueColor = if (aircraft.onGround || aircraft.etaMinutesToFocus != null) tierColor else palette.textPrimary
            )
            MetricBlock(
                label = "当前位置",
                value = if (aircraft.isAtFocusAirport) "${focusAirport.iata} 本场" else "${dirCn} ${aircraft.distanceToFocusKm.toInt()}km",
                valueColor = palette.textPrimary
            )
            MetricBlock(
                label = if (aircraft.onGround) "地面速度" else "高度 / 地速",
                value = if (aircraft.onGround) "${aircraft.groundSpeedKmh} km/h" else "${aircraft.altitudeMeters}m · ${aircraft.groundSpeedKmh}",
                valueColor = palette.textPrimary
            )
        }

        Spacer(Modifier.height(10.dp))

        // Three crisp Apple-minimalist actions: Watch | Weight & Feedback | Lock-Screen Pin
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (aircraft.rarity.isWatchedMatch) palette.legendary.copy(alpha = 0.16f)
                        else palette.surfaceElevated
                    )
                    .clickable(onClick = onToggleWatch)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (aircraft.rarity.isWatchedMatch) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = null,
                    tint = if (aircraft.rarity.isWatchedMatch) palette.legendary else palette.textPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (aircraft.rarity.isWatchedMatch) "已关注" else "关注",
                    color = if (aircraft.rarity.isWatchedMatch) palette.legendary else palette.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .weight(1.1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (aircraft.rarity.isCustomWeight) palette.accent.copy(alpha = 0.14f)
                        else palette.surfaceElevated
                    )
                    .clickable(onClick = onAdjustWeight)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = if (aircraft.rarity.isCustomWeight) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "权重/反馈",
                    color = if (aircraft.rarity.isCustomWeight) palette.accent else palette.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .weight(1.15f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isPinnedOnLockScreen) palette.accent else palette.surfaceElevated)
                    .clickable(onClick = onPinToLockScreen)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockClock,
                    contentDescription = null,
                    tint = if (isPinnedOnLockScreen) Color.White else palette.accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isPinnedOnLockScreen) "锁屏追踪中" else "锁屏卡片",
                    color = if (isPinnedOnLockScreen) Color.White else palette.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RouteBannerStrip(
    aircraft: Aircraft,
    accentColor: Color
) {
    val palette = LocalApplePalette.current
    val origCode = aircraft.originIata?.takeIf { it.isNotBlank() }
    val destCode = aircraft.destIata?.takeIf { it.isNotBlank() }
    val origName = aircraft.originAirportName ?: origCode ?: "起飞机场未知"
    val destName = aircraft.destAirportName ?: destCode ?: "目的地未知"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.groupedBackground.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "起飞机场",
                color = palette.textTertiary,
                fontSize = 10.sp
            )
            Spacer(Modifier.height(1.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = origName,
                    color = if (origCode != null) palette.textPrimary else palette.textTertiary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (origCode != null && origName != origCode) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = origCode,
                        style = tabularNumberStyle(11, FontWeight.Medium, palette.textSecondary)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Flight,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(90f)
            )
            Text(
                text = "→",
                color = palette.textTertiary,
                fontSize = 10.sp
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = "目的地机场",
                color = palette.textTertiary,
                fontSize = 10.sp
            )
            Spacer(Modifier.height(1.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (destCode != null && destName != destCode) {
                    Text(
                        text = destCode,
                        style = tabularNumberStyle(11, FontWeight.Medium, palette.textSecondary)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = destName,
                    color = if (destCode != null) palette.textPrimary else palette.textTertiary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RolePill(role: AircraftRole) {
    val palette = LocalApplePalette.current
    val color = when (role) {
        AircraftRole.CARGO -> if (palette.isDark) Color(0xFFFF9F0A) else Color(0xFFC96A00)
        AircraftRole.MILITARY, AircraftRole.GOVERNMENT_VIP, AircraftRole.TEST_OR_SPECIAL -> palette.mythic
        AircraftRole.BIZJET -> palette.epic
        AircraftRole.PASSENGER -> palette.textSecondary
        AircraftRole.UNKNOWN -> palette.textTertiary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (palette.isDark) 0.2f else 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = role.shortLabel,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun StatusPill(status: FlightStatus) {
    val palette = LocalApplePalette.current
    val color = when (status) {
        FlightStatus.PARKED -> palette.textSecondary
        FlightStatus.TAXIING, FlightStatus.TAKEOFF_ROLL -> palette.legendary
        FlightStatus.APPROACHING -> palette.accent
        FlightStatus.CLIMBING -> palette.switchOn
        FlightStatus.CRUISING -> palette.textSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (palette.isDark) 0.2f else 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = status.shortLabel,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MetricBlock(label: String, value: String, valueColor: Color) {
    val palette = LocalApplePalette.current
    Column {
        Text(text = label, color = palette.textSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = tabularNumberStyle(14, FontWeight.SemiBold, valueColor))
    }
}

@Composable
private fun AirportArrivalsDrawer(
    airport: Airport,
    arrivals: List<Aircraft>,
    showOnlinePhoto: Boolean,
    expanded: Boolean,
    demoEnabled: Boolean,
    onToggleExpand: () -> Unit,
    onEnableDemo: () -> Unit,
    onSelectArrival: (Aircraft) -> Unit
) {
    val palette = LocalApplePalette.current
    val onGroundCount = remember(arrivals) { arrivals.count { it.isAtFocusAirport } }
    val inboundCount = remember(arrivals) { arrivals.count { it.isApproachingFocus } }
    val nextRare = arrivals.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surfaceTranslucent)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(20.dp))
    ) {
        // Handle + Collapsed Summary Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.textTertiary.copy(alpha = 0.55f))
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${airport.nameCn} · 稀有机型雷达",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (nextRare != null) {
                            val summaryHead = buildString {
                                if (onGroundCount > 0) append("本场 $onGroundCount 架")
                                if (inboundCount > 0) {
                                    if (isNotEmpty()) append(" · ")
                                    append("进港 $inboundCount 架")
                                }
                                if (isEmpty()) append("周边 ${arrivals.size} 架")
                            }
                            val statusInfo = when {
                                nextRare.isAtFocusAirport -> nextRare.status.shortLabel
                                nextRare.etaMinutesToFocus != null -> "${nextRare.etaMinutesToFocus}分钟后到"
                                else -> nextRare.status.shortLabel
                            }
                            "$summaryHead · ${nextRare.displayTitle}（$statusInfo）"
                        } else {
                            "当前本场及周边暂无稀有机型"
                        },
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Expanded Arrival List
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp)
            ) {
                AppleHairline(indentStart = false)
                if (arrivals.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "附近空域暂未捕获到稀有或宽体进港飞机",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                        if (!demoEnabled) {
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accent.copy(alpha = 0.14f))
                                    .clickable(onClick = onEnableDemo)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "开启模拟雷达演练预览效果",
                                    color = palette.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(arrivals, key = { it.hex }) { ac ->
                            val color = palette.colorFor(ac.rarity.tier)
                            val dir = CoordTransform.compassDirectionCn(ac.bearingFromFocusDeg)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectArrival(ac) }
                                    .padding(horizontal = 16.dp, vertical = 11.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Crisp vertical rarity color bar (no mismatched generic stock thumbnail)
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(38.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = ac.displayTitle,
                                                color = palette.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            RarityBadge(ac.rarity.tier, compact = true)
                                            Spacer(Modifier.width(4.dp))
                                            RolePill(role = ac.role)
                                            Spacer(Modifier.width(4.dp))
                                            StatusPill(status = ac.status)
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (ac.isAtFocusAirport) {
                                                "${ac.airlineName} · ${ac.registration.ifBlank { ac.callsign }} · ${ac.routeText} · ${airport.iata}本场"
                                            } else {
                                                "${ac.airlineName} · ${ac.registration.ifBlank { ac.callsign }} · ${ac.routeText} · ${dir}${ac.distanceToFocusKm.toInt()}km"
                                            },
                                            color = palette.textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = when {
                                                ac.isAtFocusAirport -> ac.status.shortLabel
                                                ac.etaMinutesToFocus != null -> "${ac.etaMinutesToFocus} 分钟"
                                                else -> "${ac.distanceToFocusKm.toInt()}km"
                                            },
                                            style = tabularNumberStyle(14, FontWeight.SemiBold, color)
                                        )
                                        Text(
                                            text = when {
                                                ac.isAtFocusAirport -> "本场在场"
                                                ac.isApproachingFocus -> "预计落地"
                                                else -> ac.status.shortLabel
                                            },
                                            color = palette.textTertiary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                // Crisp hairline progress bar for approaching aircraft
                                ac.progressPercent?.let { prog ->
                                    Spacer(Modifier.height(7.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp)
                                            .height(2.5.dp)
                                            .clip(CircleShape)
                                            .background(palette.hairline)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(prog / 100f)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                    }
                                }
                            }
                            AppleHairline()
                        }
                    }
                }
            }
        }
    }
}
