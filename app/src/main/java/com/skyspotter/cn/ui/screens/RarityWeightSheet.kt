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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skyspotter.cn.data.AppUpdater
import com.skyspotter.cn.model.*
import com.skyspotter.cn.ui.components.*
import com.skyspotter.cn.ui.theme.LocalApplePalette

private enum class WeightFeedbackDirection(val label: String) {
    TOO_HIGH("觉得偏高"),
    TOO_LOW("觉得偏低")
}

private val popularWeightTypes: List<Pair<String, String>> = listOf(
    "B748" to "747-8",
    "B744" to "747-400",
    "A388" to "A380",
    "MD11" to "MD-11",
    "B77F" to "777F",
    "B77W" to "777-300ER",
    "A35K" to "A350-1000",
    "C919" to "C919",
    "B789" to "787-9",
    "A346" to "A340-600",
    "IL76" to "伊尔-76",
    "A124" to "安-124"
)

/**
 * Per-aircraft Rarity Weight Tuning & Feedback Dialog opened directly from SelectedAircraftCard.
 * Lets spotters independently adjust PASSENGER vs CARGO weight for this model (e.g. 747 Cargo -> Blue,
 * 747 Passenger -> Gold/Purple) and send structured weight feedback to the author.
 */
@Composable
fun AircraftRarityWeightDialog(
    aircraft: Aircraft,
    settings: AppSettings,
    onSetOverride: (typeCode: String, scope: RarityRoleScope, tier: RarityTier?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current
    val appVersion = remember(context) { AppUpdater.currentVersionName(context) }

    val baseType = remember(aircraft.typeCode) {
        RarityDatabase.normalizeOverrideBaseType(aircraft.typeCode).ifBlank { aircraft.typeCode.uppercase() }
    }
    val modelName = remember(baseType) { RarityDatabase.modelNameFor(baseType) }
    val initialScope = remember(aircraft.role) { aircraft.role.toWeightScope() }

    var selectedScope by remember(aircraft.hex) { mutableStateOf(initialScope) }
    val overrideKey = RarityOverrideKey.of(baseType, selectedScope)
    val defaultTier = remember(baseType, selectedScope) {
        RarityDatabase.defaultTierFor(baseType, selectedScope)
    }
    val currentOverride = settings.customRarityOverrides[overrideKey]
    val effectiveTier = currentOverride ?: defaultTier

    var feedbackDir by remember(baseType, selectedScope, effectiveTier) {
        mutableStateOf(
            if (effectiveTier.rank > defaultTier.rank) WeightFeedbackDirection.TOO_LOW
            else WeightFeedbackDirection.TOO_HIGH
        )
    }
    var feedbackNote by remember { mutableStateOf("") }

    fun buildWeightFeedback(): String {
        val suggested = if (currentOverride != null) {
            "${tierColorName(currentOverride)}（${currentOverride.label}）"
        } else {
            if (feedbackDir == WeightFeedbackDirection.TOO_HIGH) "建议下调" else "建议上调"
        }
        return buildString {
            appendLine("【天际雷达 · 稀有度权重反馈】")
            appendLine("机型：$modelName ($baseType) · 身份：${selectedScope.label}")
            appendLine("参考航班：${aircraft.airlineName.ifBlank { "-" }} · ${aircraft.registration.ifBlank { "-" }} · ${aircraft.callsign}")
            appendLine("系统默认：${tierColorName(defaultTier)}（${defaultTier.label}）")
            appendLine("用户判断：${feedbackDir.label} · 期望档位：$suggested")
            if (feedbackNote.isNotBlank()) {
                appendLine("补充说明：${feedbackNote.trim()}")
            }
            appendLine("---")
            append("版本：v$appVersion · 当前机场：${settings.selectedAirportIata}")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface)
                .border(0.5.dp, palette.hairline, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "稀有度权重调整",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$modelName ($baseType) · 客机/货机可独立设置",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(palette.groupedBackground)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Role scope selector: easily switch between 客机 & 货机 for the same model
            Text(
                text = "选择要调整的身份（客机与货机互不影响）",
                color = palette.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 7.dp)
            )
            AppleSegmentedControl(
                options = listOf(RarityRoleScope.PASSENGER, RarityRoleScope.CARGO, RarityRoleScope.BIZJET, RarityRoleScope.SPECIAL),
                selected = selectedScope,
                labelOf = { it.label },
                onSelect = { selectedScope = it }
            )

            Spacer(Modifier.height(12.dp))

            // Current status summary bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.groupedBackground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "$modelName · ${selectedScope.label}",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (currentOverride != null) {
                            "已自定义（系统默认：${tierColorName(defaultTier)}·${defaultTier.label}）"
                        } else {
                            "当前使用系统默认权重"
                        },
                        color = palette.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
                RarityBadge(effectiveTier)
            }

            Spacer(Modifier.height(12.dp))

            // 5-tier color weight selector
            Text(
                text = "手动设置该机型（${selectedScope.label}）的稀有度颜色",
                color = palette.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            RarityTierSelectorGrid(
                selectedTier = effectiveTier,
                defaultTier = defaultTier,
                onSelect = { chosen ->
                    if (baseType.isBlank()) {
                        Toast.makeText(context, "该目标缺少机型代码，无法按机型调权", Toast.LENGTH_SHORT).show()
                    } else {
                        val toSave = if (chosen == defaultTier) null else chosen
                        onSetOverride(baseType, selectedScope, toSave)
                        Toast.makeText(
                            context,
                            if (toSave == null) "已恢复 $baseType（${selectedScope.label}）默认权重"
                            else "已将 $baseType（${selectedScope.label}）调整为${tierColorName(chosen)}（${chosen.label}）",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            if (currentOverride != null) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.groupedBackground)
                        .clickable {
                            onSetOverride(baseType, selectedScope, null)
                            Toast.makeText(context, "已恢复系统默认权重", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "恢复该项系统默认（${tierColorName(defaultTier)}·${defaultTier.label}）",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            AppleHairline(indentStart = false)
            Spacer(Modifier.height(14.dp))

            // User Weight Feedback section
            Text(
                text = "反馈默认权重高低（帮助优化全员默认分级）",
                color = palette.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            AppleSegmentedControl(
                options = WeightFeedbackDirection.entries,
                selected = feedbackDir,
                labelOf = { it.label },
                onSelect = { feedbackDir = it }
            )

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.groupedBackground)
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(11.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (feedbackNote.isEmpty()) {
                    Text(
                        text = "可选理由（例如：浦东每天多班747货机，建议默认蓝）",
                        color = palette.textTertiary,
                        fontSize = 12.5.sp
                    )
                }
                BasicTextField(
                    value = feedbackNote,
                    onValueChange = { feedbackNote = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.groupedBackground)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(11.dp))
                        .clickable {
                            copyToClipboard(context, "稀有度权重反馈", buildWeightFeedback())
                            Toast.makeText(context, "已复制权重反馈，可粘贴发送给 QQ $AUTHOR_QQ", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "复制反馈",
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.accent)
                        .clickable {
                            copyToClipboard(context, "稀有度权重反馈", buildWeightFeedback())
                            openAuthorQq(context, hasDraft = true)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "反馈给作者 QQ",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Full Custom Rarity Weight Manager Sheet opened from SettingsSheet.
 * Allows spotters to configure any model + passenger/cargo role independently and reset overrides.
 */
@Composable
fun RarityWeightManagerSheet(
    settings: AppSettings,
    onSetOverride: (typeCode: String, scope: RarityRoleScope, tier: RarityTier?) -> Unit,
    onClearAllOverrides: () -> Unit
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current

    var draftType by remember { mutableStateOf("B748") }
    var draftScope by remember { mutableStateOf(RarityRoleScope.CARGO) }

    val normalizedType = RarityDatabase.normalizeOverrideBaseType(draftType)
    val defaultTier = remember(normalizedType, draftScope) {
        if (normalizedType.isNotBlank()) RarityDatabase.defaultTierFor(normalizedType, draftScope)
        else RarityTier.COMMON
    }
    val currentOverride = if (normalizedType.isNotBlank()) {
        settings.customRarityOverrides[RarityOverrideKey.of(normalizedType, draftScope)]
    } else null
    val effectiveTier = currentOverride ?: defaultTier

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.86f)
            .background(palette.groupedBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "稀有度权重自定义",
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
        )
        Text(
            text = "按「机型 + 客机/货机」独立调整颜色档位，例如 747 货机调蓝、747 客机调金",
            color = palette.textSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // 1. Add / Edit Rule Card
        AppleSectionHeader("选择机型与身份")
        AppleSectionCard {
            Column(Modifier.padding(14.dp)) {
                // Quick preset chips
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    popularWeightTypes.forEach { (code, label) ->
                        val active = normalizedType == code
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.accent.copy(alpha = 0.16f) else palette.groupedBackground)
                                .border(
                                    0.5.dp,
                                    if (active) palette.accent else palette.hairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { draftType = code }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.accent else palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Custom ICAO input
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.groupedBackground)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (draftType.isEmpty()) {
                        Text(
                            text = "输入任意 ICAO 机型代码（如 B748 / B744 / B763 / A333）",
                            color = palette.textTertiary,
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = draftType,
                        onValueChange = { draftType = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(10.dp))

                AppleSegmentedControl(
                    options = listOf(RarityRoleScope.PASSENGER, RarityRoleScope.CARGO, RarityRoleScope.BIZJET, RarityRoleScope.SPECIAL),
                    selected = draftScope,
                    labelOf = { it.label },
                    onSelect = { draftScope = it }
                )

                if (normalizedType.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${RarityDatabase.modelNameFor(normalizedType)} · ${draftScope.label}",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "默认：${tierColorName(defaultTier)}",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    RarityTierSelectorGrid(
                        selectedTier = effectiveTier,
                        defaultTier = defaultTier,
                        onSelect = { chosen ->
                            val toSave = if (chosen == defaultTier) null else chosen
                            onSetOverride(normalizedType, draftScope, toSave)
                            Toast.makeText(
                                context,
                                if (toSave == null) "已恢复 $normalizedType（${draftScope.label}）默认档位"
                                else "已保存：$normalizedType（${draftScope.label}）→ ${tierColorName(chosen)}（${chosen.label}）",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            }
        }

        // 2. Active Custom Rules List
        val parsedOverrides = remember(settings.customRarityOverrides) {
            settings.customRarityOverrides.entries.mapNotNull { (k, v) ->
                RarityOverrideKey.parse(k)?.let { (tc, sc) -> Triple(tc, sc, v) }
            }.sortedWith(compareByDescending<Triple<String, RarityRoleScope, RarityTier>> { it.third.rank }.thenBy { it.first })
        }

        AppleSectionHeader("已自定义的权重规则（${parsedOverrides.size}）")
        AppleSectionCard {
            if (parsedOverrides.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "当前全部使用系统默认权重",
                        color = palette.textSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "在上方选择机型和客/货机身份，或在雷达中点选任意飞机即可微调",
                        color = palette.textTertiary,
                        fontSize = 12.sp
                    )
                }
            } else {
                parsedOverrides.forEachIndexed { idx, (tc, scope, tier) ->
                    val def = RarityDatabase.defaultTierFor(tc, scope)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                draftType = tc
                                draftScope = scope
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${RarityDatabase.modelNameFor(tc)} ($tc)",
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.groupedBackground)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = scope.label,
                                        color = palette.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "系统默认：${tierColorName(def)}（${def.label}）",
                                color = palette.textTertiary,
                                fontSize = 11.5.sp
                            )
                        }
                        RarityBadge(tier, compact = true)
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "恢复默认",
                            tint = palette.textTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onSetOverride(tc, scope, null) }
                        )
                    }
                    if (idx < parsedOverrides.lastIndex) AppleHairline()
                }
                AppleHairline(indentStart = false)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onClearAllOverrides()
                            Toast.makeText(context, "已清空全部自定义权重，恢复系统默认", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "全部恢复系统默认",
                        color = palette.destructive,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun RarityTierSelectorGrid(
    selectedTier: RarityTier,
    defaultTier: RarityTier,
    onSelect: (RarityTier) -> Unit
) {
    val palette = LocalApplePalette.current
    val ordered = listOf(
        RarityTier.MYTHIC,
        RarityTier.LEGENDARY,
        RarityTier.EPIC,
        RarityTier.RARE,
        RarityTier.COMMON
    )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ordered.chunked(3).forEach { rowTiers ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                rowTiers.forEach { tier ->
                    val color = palette.colorFor(tier)
                    val isSelected = selectedTier == tier
                    val isDefault = defaultTier == tier
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (isSelected) color.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
                                else palette.groupedBackground
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) color else palette.hairline,
                                shape = RoundedCornerShape(11.dp)
                            )
                            .clickable { onSelect(tier) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "${tierColorName(tier)}·${tier.shortLabel}",
                            color = if (isSelected) color else palette.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (isDefault && !isSelected) {
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "默",
                                color = palette.textTertiary,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                }
                if (rowTiers.size < 3) {
                    repeat(3 - rowTiers.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun tierColorName(tier: RarityTier): String = when (tier) {
    RarityTier.MYTHIC -> "红"
    RarityTier.LEGENDARY -> "金"
    RarityTier.EPIC -> "紫"
    RarityTier.RARE -> "蓝"
    RarityTier.COMMON -> "灰"
}
