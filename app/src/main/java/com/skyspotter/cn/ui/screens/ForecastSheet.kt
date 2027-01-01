package com.skyspotter.cn.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.data.ForecastUiState
import com.skyspotter.cn.model.*
import com.skyspotter.cn.ui.components.*
import com.skyspotter.cn.ui.theme.LocalApplePalette

private enum class ForecastTab(val label: String) {
    PLANNED("计划降落"),
    FOLLOWS("关注管理")
}

private enum class ForecastFilter(val label: String) {
    FOLLOWED("关注机场"),
    ALL("全部国内"),
    SOON("近期计划")
}

private val quickRareWatchTypes = listOf(
    "A388" to "A380-800",
    "B748" to "B747-8",
    "B744" to "B747-400",
    "C919" to "C919",
    "A124" to "安-124",
    "MD11" to "MD-11",
    "A337" to "A330-743L",
    "A35K" to "A350-1000"
)

@Composable
fun ForecastSheet(
    forecastState: ForecastUiState,
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleWatch: (String) -> Unit,
    onRefreshForecasts: () -> Unit,
    onSendTestForecastAlert: () -> Unit
) {
    val palette = LocalApplePalette.current
    var activeTab by remember { mutableStateOf(ForecastTab.PLANNED) }
    var filter by remember { mutableStateOf(ForecastFilter.ALL) }

    val matchedCount = remember(forecastState.items, settings.forecastLeadDays) {
        forecastState.upcomingMatchedCount(settings.forecastLeadDays)
    }

    val displayedItems = remember(forecastState.items, filter, settings.forecastLeadDays) {
        when (filter) {
            ForecastFilter.FOLLOWED -> forecastState.items.filter { it.matchesFollowedAirport || it.matchesWatchedAircraft }
            ForecastFilter.SOON -> forecastState.items.filter { it.daysUntilArrival != null && it.daysUntilArrival in 0..settings.forecastLeadDays }
            ForecastFilter.ALL -> forecastState.items
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
            .background(palette.groupedBackground)
            .padding(horizontal = 16.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "稀有动向与预告",
                    color = palette.textPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "已关注 ${settings.favoriteAirports.size} 个机场 · ${settings.watchedIdentifiers.size} 项飞机/机型 · 匹配 $matchedCount 条",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
            if (forecastState.isRefreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent
                )
            } else {
                IconButton(
                    onClick = onRefreshForecasts,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新预告",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Top segmented control
        AppleSegmentedControl(
            options = ForecastTab.entries,
            selected = activeTab,
            labelOf = { it.label },
            onSelect = { activeTab = it }
        )

        Spacer(Modifier.height(12.dp))

        when (activeTab) {
            ForecastTab.PLANNED -> {
                PlannedArrivalsTab(
                    forecastState = forecastState,
                    displayedItems = displayedItems,
                    filter = filter,
                    settings = settings,
                    onFilterChange = { filter = it },
                    onToggleWatch = onToggleWatch,
                    onRefreshForecasts = onRefreshForecasts,
                    onEnableDemo = {
                        onUpdateSettings { it.copy(demoSimulationMode = true) }
                        onRefreshForecasts()
                    }
                )
            }
            ForecastTab.FOLLOWS -> {
                FollowManagerTab(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onToggleWatch = onToggleWatch,
                    onRefreshForecasts = onRefreshForecasts,
                    onSendTestForecastAlert = onSendTestForecastAlert
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.PlannedArrivalsTab(
    forecastState: ForecastUiState,
    displayedItems: List<RareForecastItem>,
    filter: ForecastFilter,
    settings: AppSettings,
    onFilterChange: (ForecastFilter) -> Unit,
    onToggleWatch: (String) -> Unit,
    onRefreshForecasts: () -> Unit,
    onEnableDemo: () -> Unit
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current

    // Filter pills + active sources strip
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ForecastFilter.entries.forEach { f ->
            val selected = filter == f
            val label = if (f == ForecastFilter.SOON) "${settings.forecastLeadDays}天内" else f.label
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) palette.accent.copy(alpha = 0.16f) else palette.surface)
                    .border(
                        0.5.dp,
                        if (selected) palette.accent else palette.hairline,
                        RoundedCornerShape(9.dp)
                    )
                    .clickable { onFilterChange(f) }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    color = if (selected) palette.accent else palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }

    if (forecastState.activeSources.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "已整合公开资讯源：${forecastState.activeSources.joinToString(" · ")}",
            color = palette.textTertiary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    Spacer(Modifier.height(10.dp))

    if (displayedItems.isEmpty()) {
        AppleSectionCard(modifier = Modifier.padding(top = 6.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.EventNote,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = forecastState.errorMessage
                        ?: if (filter == ForecastFilter.FOLLOWED) "暂未检索到已关注机场的稀有计划降落资讯"
                        else if (filter == ForecastFilter.SOON) "未来 ${settings.forecastLeadDays} 天内暂未匹配到明确日期的稀有预告"
                        else "暂未获取到稀有航班预告",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (filter != ForecastFilter.ALL) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.groupedBackground)
                                .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                                .clickable { onFilterChange(ForecastFilter.ALL) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "查看全部资讯",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .clickable(onClick = if (settings.demoSimulationMode) onRefreshForecasts else onEnableDemo)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (settings.demoSimulationMode) "刷新演练预告" else "开启演练模式预览",
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(displayedItems, key = { it.id }) { item ->
                RareForecastCard(
                    item = item,
                    showOnlinePhoto = settings.showOnlineAircraftPhotos,
                    isWatched = (item.registration != null && item.registration in settings.watchedIdentifiers) ||
                        item.aircraftTypeCode in settings.watchedIdentifiers,
                    onToggleWatch = {
                        val key = item.registration ?: item.aircraftTypeCode
                        onToggleWatch(key)
                    },
                    onOpenSource = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun RareForecastCard(
    item: RareForecastItem,
    showOnlinePhoto: Boolean,
    isWatched: Boolean,
    onToggleWatch: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val palette = LocalApplePalette.current
    val tierColor = palette.colorFor(item.rarityTier)
    val isUrgent = item.daysUntilArrival != null && item.daysUntilArrival in 0..3

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(
                width = if (item.matchesFollowedAirport || item.matchesWatchedAircraft) 0.9.dp else 0.5.dp,
                color = if (item.matchesFollowedAirport || item.matchesWatchedAircraft) tierColor.copy(alpha = 0.5f) else palette.hairline,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Exact airframe photo ONLY if this forecast names a specific registration AND a real photo exists
            if (!item.registration.isNullOrBlank()) {
                ExactAircraftPhotoView(
                    registration = item.registration,
                    enabled = showOnlinePhoto,
                    modifier = Modifier
                        .padding(end = 11.dp)
                        .width(92.dp),
                    height = 58.dp,
                    cornerRadius = 11.dp,
                    compact = true
                )
            }

            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Countdown / date pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isUrgent) tierColor.copy(alpha = 0.18f)
                                else palette.groupedBackground
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.plannedDateLabel,
                            color = if (isUrgent) tierColor else palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Target airport tag
                    Text(
                        text = buildString {
                            if (item.matchesFollowedAirport) append("★ ")
                            append(item.airportNameCn)
                            item.airportIata?.let { append(" $it") }
                        },
                        color = if (item.matchesFollowedAirport) palette.accent else palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (item.matchesFollowedAirport) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    RarityBadge(item.rarityTier, compact = true)
                }

                Spacer(Modifier.height(5.dp))

                Text(
                    text = item.aircraftTitle,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(3.dp))

                // Concise condensed message
                Text(
                    text = item.conciseSummary,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(9.dp))
        AppleHairline(indentStart = false)
        Spacer(Modifier.height(7.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "来源：${item.sourceName} · ${formatRelativeAge(item.publishedAtMs)}",
                color = palette.textTertiary,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Quick watch toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isWatched) palette.mythic.copy(alpha = 0.16f) else palette.groupedBackground)
                    .clickable(onClick = onToggleWatch)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isWatched) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = null,
                    tint = if (isWatched) palette.mythic else palette.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = if (isWatched) "已关注" else "关注机型",
                    color = if (isWatched) palette.mythic else palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!item.sourceUrl.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.accent.copy(alpha = 0.12f))
                        .clickable { onOpenSource(item.sourceUrl) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "原文",
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.FollowManagerTab(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleWatch: (String) -> Unit,
    onRefreshForecasts: () -> Unit,
    onSendTestForecastAlert: () -> Unit
) {
    val palette = LocalApplePalette.current
    var watchDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
    ) {
        // 1. Advance Alert Switches
        AppleSectionHeader("提前提醒设置")
        AppleSectionCard {
            AppleToggleRow(
                title = "计划降落提前提醒",
                subtitle = "未来几天内有稀有飞机计划降落关注机场或命中关注机型时，提前推送通知",
                checked = settings.forecastAlertsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(forecastAlertsEnabled = v) } }
            )
            AppleHairline()
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "提前提醒窗口",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AppleSegmentedControl(
                    options = listOf(1, 3, 7),
                    selected = when {
                        settings.forecastLeadDays <= 1 -> 1
                        settings.forecastLeadDays <= 3 -> 3
                        else -> 7
                    },
                    labelOf = { "${it}天内" },
                    onSelect = { days ->
                        onUpdateSettings { it.copy(forecastLeadDays = days) }
                        onRefreshForecasts()
                    }
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .clickable(onClick = onSendTestForecastAlert)
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "发送一条测试提前预告提醒",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 2. Followed Airports
        AppleSectionHeader("关注的机场（点按勾选或取消）")
        AppleSectionCard {
            Column(Modifier.padding(14.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AirportCatalog.all.forEach { ap ->
                        val followed = ap.iata in settings.favoriteAirports
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (followed) palette.accent.copy(alpha = 0.16f)
                                    else palette.groupedBackground
                                )
                                .border(
                                    0.5.dp,
                                    if (followed) palette.accent.copy(alpha = 0.55f) else palette.hairline,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    onUpdateSettings { s ->
                                        val next = s.favoriteAirports.toMutableSet()
                                        if (ap.iata in next) next.remove(ap.iata) else next.add(ap.iata)
                                        s.copy(favoriteAirports = next)
                                    }
                                    onRefreshForecasts()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (followed) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = "${ap.nameCn} ${ap.iata}",
                                color = if (followed) palette.accent else palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (followed) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // 3. Watched Aircraft / Types
        AppleSectionHeader("关注的飞机 / 稀有机型")
        AppleSectionCard {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "支持输入注册号（如 B-919A）、航班号或机型代码（如 A388 / B748 / A124）",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.groupedBackground)
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        if (watchDraft.isEmpty()) {
                            Text("输入 B-2485 / A388 / CCA981", color = palette.textTertiary, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = watchDraft,
                            onValueChange = { watchDraft = it.uppercase() },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(palette.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent)
                            .clickable {
                                val clean = watchDraft.trim().uppercase()
                                if (clean.isNotEmpty()) {
                                    onToggleWatch(clean)
                                    watchDraft = ""
                                    onRefreshForecasts()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text("添加", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "热门稀有机型快捷关注",
                    color = palette.textTertiary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    quickRareWatchTypes.forEach { (code, label) ->
                        val active = code in settings.watchedIdentifiers
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (active) palette.mythic.copy(alpha = 0.16f)
                                    else palette.groupedBackground
                                )
                                .border(
                                    0.5.dp,
                                    if (active) palette.mythic.copy(alpha = 0.5f) else palette.hairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    onToggleWatch(code)
                                    onRefreshForecasts()
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (active) "★ $label" else "+ $label",
                                color = if (active) palette.mythic else palette.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                if (settings.watchedIdentifiers.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    AppleHairline(indentStart = false)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "当前关注清单（点按移除）",
                        color = palette.textTertiary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.watchedIdentifiers.sorted().forEach { item ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.mythic.copy(alpha = 0.14f))
                                    .border(0.5.dp, palette.mythic.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        onToggleWatch(item)
                                        onRefreshForecasts()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "★ $item",
                                    color = palette.mythic,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "移除",
                                    tint = palette.mythic,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

private fun formatRelativeAge(tsMs: Long): String {
    val diffMin = ((System.currentTimeMillis() - tsMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 5 -> "刚刚"
        diffMin < 60 -> "${diffMin}分钟前"
        diffMin < 24 * 60 -> "${diffMin / 60}小时前"
        else -> "${diffMin / (24 * 60)}天前"
    }
}
