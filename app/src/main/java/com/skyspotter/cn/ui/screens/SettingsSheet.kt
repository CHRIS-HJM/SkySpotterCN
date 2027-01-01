package com.skyspotter.cn.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.data.AppReleaseInfo
import com.skyspotter.cn.data.AppUpdater
import com.skyspotter.cn.data.UpdateCheckResult
import com.skyspotter.cn.model.*
import com.skyspotter.cn.notification.SoundManager
import com.skyspotter.cn.ui.components.*
import com.skyspotter.cn.ui.theme.LocalApplePalette
import kotlinx.coroutines.launch

@Composable
fun SettingsSheet(
    settings: AppSettings,
    soundManager: SoundManager,
    availableUpdate: AppReleaseInfo?,
    onOpenUpdateDialog: (AppReleaseInfo) -> Unit,
    onOpenWeightManager: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onToggleBackgroundCard: (Boolean) -> Unit,
    onPickCustomAudioForTier: (RarityTier) -> Unit,
    onSendTestAlert: (RarityTier) -> Unit,
    onRefreshNow: () -> Unit
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember(context) { AppUpdater.currentVersionName(context) }

    var expandedSoundTier by remember { mutableStateOf<RarityTier?>(null) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusHint by remember { mutableStateOf<String?>(null) }
    var newWatchInput by remember { mutableStateOf("") }
    var customTileDraft by remember(settings.customTileUrl) { mutableStateOf(settings.customTileUrl) }
    var customAdsbDraft by remember(settings.customAdsbEndpoint) { mutableStateOf(settings.customAdsbEndpoint) }
    var customForecastDraft by remember(settings.customForecastFeedUrl) { mutableStateOf(settings.customForecastFeedUrl) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
            .background(palette.groupedBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "设置与开关",
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
        )
        Text(
            text = "按需开启功能，保持雷达界面简洁专注",
            color = palette.textSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // 1. Appearance (Only Light / True Black / System)
        AppleSectionHeader("外观")
        AppleSectionCard {
            Box(Modifier.padding(12.dp)) {
                AppleSegmentedControl(
                    options = ThemeMode.entries,
                    selected = settings.themeMode,
                    labelOf = { it.label },
                    onSelect = { mode -> onUpdate { it.copy(themeMode = mode) } }
                )
            }
        }

        // 2. Map Sources (Zero-config for beginners, extensible for advanced users)
        AppleSectionHeader("地图源（免配置即用 · 支持进阶扩展）")
        AppleSectionCard {
            MapSourceType.entries.forEachIndexed { idx, source ->
                val selected = settings.mapSource == source
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdate { it.copy(mapSource = source) } }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = source.label,
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = source.subtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (idx < MapSourceType.entries.lastIndex) AppleHairline()
            }

            if (settings.mapSource == MapSourceType.CUSTOM_XYZ) {
                AppleHairline(indentStart = false)
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "自定义 XYZ 瓦片地址模板",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.groupedBackground)
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (customTileDraft.isEmpty()) {
                                Text(
                                    text = "https://tile.example.com/{z}/{x}/{y}.png",
                                    color = palette.textTertiary,
                                    fontSize = 13.sp
                                )
                            }
                            BasicTextField(
                                value = customTileDraft,
                                onValueChange = {
                                    customTileDraft = it
                                    onUpdate { s -> s.copy(customTileUrl = it) }
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                AppleHairline()
                AppleToggleRow(
                    title = "启用 GCJ-02 火星坐标纠偏",
                    subtitle = "接入高德/腾讯系自定义瓦片时开启，确保飞机与跑道对齐",
                    checked = settings.customTileUsesGcj02,
                    onCheckedChange = { v -> onUpdate { it.copy(customTileUsesGcj02 = v) } }
                )
            }
        }

        // 3. Radar Layer Toggles
        AppleSectionHeader("雷达显示开关")
        AppleSectionCard {
            AppleToggleRow(
                title = "隐藏常见机型",
                subtitle = "只显示少见（蓝）、稀有（紫）、超级稀有（金）与世界瞩目（红）飞机",
                checked = settings.hideCommonAircraft,
                onCheckedChange = { v -> onUpdate { it.copy(hideCommonAircraft = v) } }
            )
            AppleHairline()
            AppleToggleRow(
                title = "仅看进港降落航班",
                subtitle = "过滤高空过境航班，专注观察飞向当前机场的进港目标",
                checked = settings.arrivalsOnlyFilter,
                onCheckedChange = { v -> onUpdate { it.copy(arrivalsOnlyFilter = v) } }
            )
            AppleHairline()
            AppleToggleRow(
                title = "飞机信息标签",
                subtitle = "在稀有飞机图标旁展示注册号、机型与预计到达分钟",
                checked = settings.showAircraftLabels,
                onCheckedChange = { v -> onUpdate { it.copy(showAircraftLabels = v) } }
            )
            AppleHairline()
            AppleToggleRow(
                title = "飞行尾迹",
                subtitle = "绘制实时飞行轨迹线",
                checked = settings.showFlightTrails,
                onCheckedChange = { v -> onUpdate { it.copy(showFlightTrails = v) } }
            )
            AppleHairline()
            AppleToggleRow(
                title = "跑道与五边进近线",
                subtitle = "在目标机场两侧绘制 26km 主跑道延伸参考线",
                checked = settings.showRunwayLines,
                onCheckedChange = { v -> onUpdate { it.copy(showRunwayLines = v) } }
            )
            AppleHairline()
            AppleToggleRow(
                title = "距离刻度圈",
                subtitle = "显示 15km / 40km / 80km 同心圆参考圈",
                checked = settings.showRangeRings,
                onCheckedChange = { v -> onUpdate { it.copy(showRangeRings = v) } }
            )
            AppleHairline()
            AppleToggleRow(
                title = "显示本机原机实拍图",
                subtitle = "按飞机注册号检索该架飞机真实照片；未收录原机照片时自动隐藏，不展示无关机型图",
                checked = settings.showOnlineAircraftPhotos,
                onCheckedChange = { v -> onUpdate { it.copy(showOnlineAircraftPhotos = v) } }
            )
        }

        // 4. Background Lock-Screen Card & Alerts
        AppleSectionHeader("后台锁屏卡片与消息提醒")
        AppleSectionCard {
            AppleToggleRow(
                title = "锁屏实时状态卡片",
                subtitle = "后台常驻值守，在锁屏界面显示关注飞机的实时进度、距离与落地倒计时",
                checked = settings.backgroundLockScreenCard,
                onCheckedChange = onToggleBackgroundCard
            )
            AppleHairline()
            AppleToggleRow(
                title = "稀有飞机消息提醒",
                subtitle = "附近头顶飞过或即将降落时弹出通知（支持同步手表/手环）",
                checked = settings.alertsEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(alertsEnabled = v) } }
            )
            AppleHairline()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "最低提醒稀有度",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AppleSegmentedControl(
                    options = listOf(RarityTier.RARE, RarityTier.EPIC, RarityTier.LEGENDARY, RarityTier.MYTHIC),
                    selected = if (settings.minAlertTier == RarityTier.COMMON) RarityTier.RARE else settings.minAlertTier,
                    labelOf = { if (it == RarityTier.MYTHIC) "仅红" else "${it.shortLabel}+" },
                    onSelect = { tier -> onUpdate { it.copy(minAlertTier = tier) } }
                )
            }
            AppleHairline()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "进港提前提醒时间",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AppleSegmentedControl(
                    options = listOf(15, 25, 45),
                    selected = settings.arrivalAlertEtaMinutes,
                    labelOf = { "${it} 分钟前" },
                    onSelect = { m -> onUpdate { it.copy(arrivalAlertEtaMinutes = m) } }
                )
            }
            AppleHairline()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "头顶/附近触发半径",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AppleSegmentedControl(
                    options = listOf(15, 30, 50),
                    selected = settings.nearbyAlertRadiusKm,
                    labelOf = { "${it} km" },
                    onSelect = { km -> onUpdate { it.copy(nearbyAlertRadiusKm = km) } }
                )
            }
        }

        // 5. Custom Alert Sound Effects per Rarity Tier
        AppleSectionHeader("自定义提醒音效（点击试听 · 支持本地音频）")
        AppleSectionCard {
            val tiers = listOf(
                Triple(RarityTier.MYTHIC, "世界瞩目（红）提醒音效", settings.mythicSoundUri),
                Triple(RarityTier.LEGENDARY, "超级稀有（金）提醒音效", settings.legendarySoundUri),
                Triple(RarityTier.EPIC, "稀有（紫）提醒音效", settings.epicSoundUri),
                Triple(RarityTier.RARE, "少见（蓝）提醒音效", settings.rareSoundUri)
            )
            tiers.forEachIndexed { idx, (tier, title, currentSpec) ->
                val isExpanded = expandedSoundTier == tier
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedSoundTier = if (isExpanded) null else tier }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(palette.colorFor(tier))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = palette.textPrimary, fontSize = 15.sp)
                        Text(
                            text = soundManager.labelFor(currentSpec, settings.customSoundLabels),
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(
                        onClick = { soundManager.preview(currentSpec) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "试听",
                            tint = palette.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.groupedBackground.copy(alpha = 0.6f))
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        BuiltinSound.entries.forEach { sound ->
                            val picked = currentSpec == sound.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onUpdate { s ->
                                            when (tier) {
                                                RarityTier.MYTHIC -> s.copy(mythicSoundUri = sound.id)
                                                RarityTier.LEGENDARY -> s.copy(legendarySoundUri = sound.id)
                                                RarityTier.EPIC -> s.copy(epicSoundUri = sound.id)
                                                else -> s.copy(rareSoundUri = sound.id)
                                            }
                                        }
                                        soundManager.preview(sound.id)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sound.label,
                                    color = if (picked) palette.accent else palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (picked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surface)
                                    .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                                    .clickable { onPickCustomAudioForTier(tier) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "导入本地音频",
                                    color = palette.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.colorFor(tier).copy(alpha = 0.14f))
                                    .border(0.5.dp, palette.colorFor(tier).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .clickable { onSendTestAlert(tier) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "发送测试提醒",
                                    color = palette.colorFor(tier),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                if (idx < tiers.lastIndex) AppleHairline()
            }
        }

        // 6. Custom Rarity Weight Tuning & Watchlist
        AppleSectionHeader("稀有度权重自定义与特别关注")
        AppleSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenWeightManager)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "自定义机型稀有度权重",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (settings.customRarityOverrides.isEmpty()) {
                            "按客机 / 货机分别调整档位（例如 747 货机调蓝、747 客机调金）"
                        } else {
                            "已自定义 ${settings.customRarityOverrides.size} 项机型权重 · 点按管理或恢复默认"
                        },
                        color = if (settings.customRarityOverrides.isNotEmpty()) palette.accent else palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "管理稀有度权重",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            AppleHairline()
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "特别关注（加 ★ 标记并优先推送与上锁屏，不篡改客观稀有度颜色）",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.groupedBackground)
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (newWatchInput.isEmpty()) {
                            Text(
                                text = "输入注册号/机型/呼号 (如 B-919C, A388)",
                                color = palette.textTertiary,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = newWatchInput,
                            onValueChange = { newWatchInput = it.uppercase() },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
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
                                val key = newWatchInput.trim().uppercase()
                                if (key.isNotEmpty()) {
                                    onUpdate { it.copy(watchedIdentifiers = it.watchedIdentifiers + key) }
                                    newWatchInput = ""
                                    onRefreshNow()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("添加", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (settings.watchedIdentifiers.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.watchedIdentifiers.sorted().forEach { item ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.legendary.copy(alpha = 0.14f))
                                    .border(0.5.dp, palette.legendary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        onUpdate { it.copy(watchedIdentifiers = it.watchedIdentifiers - item) }
                                        onRefreshNow()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "★ $item",
                                    color = palette.legendary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "移除",
                                    tint = palette.legendary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Data Source & Demo Mode
        AppleSectionHeader("数据源与演练")
        AppleSectionCard {
            AppleToggleRow(
                title = "模拟雷达演练模式",
                subtitle = "开启后在当前机场生成多架动态彩绘/稀有机型进近，方便随时预览分级雷达与锁屏卡片",
                checked = settings.demoSimulationMode,
                onCheckedChange = { v ->
                    onUpdate { it.copy(demoSimulationMode = v) }
                    onRefreshNow()
                }
            )
            AppleHairline()
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "进阶自定义 ADS-B 接口（可选，留空自动使用内置双源）",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.groupedBackground)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    if (customAdsbDraft.isEmpty()) {
                        Text(
                            text = "https://your-feeder/v2/point/{lat}/{lon}/{dist}",
                            color = palette.textTertiary,
                            fontSize = 12.sp
                        )
                    }
                    BasicTextField(
                        value = customAdsbDraft,
                        onValueChange = {
                            customAdsbDraft = it
                            onUpdate { s -> s.copy(customAdsbEndpoint = it) }
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            AppleHairline()
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "进阶自定义稀有预告源（可选，支持 RSS / JSON）",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.groupedBackground)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    if (customForecastDraft.isEmpty()) {
                        Text(
                            text = "https://your-spotter-feed/rare-arrivals.json 或 RSS 地址",
                            color = palette.textTertiary,
                            fontSize = 12.sp
                        )
                    }
                    BasicTextField(
                        value = customForecastDraft,
                        onValueChange = {
                            customForecastDraft = it
                            onUpdate { s -> s.copy(customForecastFeedUrl = it) }
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 8. Updates, Feedback & About
        AppleSectionHeader("更新与反馈")
        AppleSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isCheckingUpdate) {
                        if (availableUpdate != null) {
                            onOpenUpdateDialog(availableUpdate)
                        } else {
                            isCheckingUpdate = true
                            updateStatusHint = null
                            scope.launch {
                                when (val res = AppUpdater.checkForUpdate(context)) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        updateStatusHint = "发现新版本 v${res.release.versionName}"
                                        onOpenUpdateDialog(res.release)
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        updateStatusHint = "已是最新版本 v${res.currentVersion}（${res.channelName}）"
                                        Toast.makeText(context, "当前已是最新版本 v${res.currentVersion}", Toast.LENGTH_SHORT).show()
                                    }
                                    is UpdateCheckResult.Error -> {
                                        updateStatusHint = res.message
                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                                isCheckingUpdate = false
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "检查软件更新",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            isCheckingUpdate -> "正在通过国内加速节点检查最新版本..."
                            availableUpdate != null -> "发现新版本 v${availableUpdate.versionName}，点按立即更新"
                            !updateStatusHint.isNullOrBlank() -> updateStatusHint!!
                            else -> "当前版本 v$currentVersion · 支持国内免代理直连更新"
                        },
                        color = if (availableUpdate != null) palette.accent else palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                if (isCheckingUpdate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                } else if (availableUpdate != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "有新版",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "检查更新",
                        tint = palette.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AppleHairline()
            AppleToggleRow(
                title = "启动时自动检查更新",
                subtitle = "开启后进入软件自动静默检测新版本，发现更新时提醒",
                checked = settings.autoCheckUpdates,
                onCheckedChange = { v -> onUpdate { it.copy(autoCheckUpdates = v) } }
            )
            AppleHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFeedbackDialog = true }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "反馈问题与建议",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "联系作者 $AUTHOR_NAME · QQ $AUTHOR_QQ",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "打开反馈窗口",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Minimalist Apple-style footer credit
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "天际雷达 · v$currentVersion",
                color = palette.textTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "作者：$AUTHOR_NAME · QQ $AUTHOR_QQ",
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal
            )
        }

        Spacer(Modifier.height(28.dp))
    }

    if (showFeedbackDialog) {
        FeedbackDialog(
            settings = settings,
            onDismiss = { showFeedbackDialog = false }
        )
    }
}
