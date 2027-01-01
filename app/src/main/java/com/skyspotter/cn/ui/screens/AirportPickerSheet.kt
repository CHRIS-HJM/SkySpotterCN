package com.skyspotter.cn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.model.Airport
import com.skyspotter.cn.model.AirportCatalog
import com.skyspotter.cn.ui.components.AppleHairline
import com.skyspotter.cn.ui.theme.LocalApplePalette

@Composable
fun AirportPickerSheet(
    selectedIata: String,
    favorites: Set<String>,
    onSelect: (Airport) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val palette = LocalApplePalette.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(query, favorites) {
        val q = query.trim().lowercase()
        val list = if (q.isBlank()) {
            AirportCatalog.all
        } else {
            AirportCatalog.all.filter {
                it.iata.lowercase().contains(q) ||
                    it.icao.lowercase().contains(q) ||
                    it.nameCn.contains(q) ||
                    it.cityCn.contains(q)
            }
        }
        list.sortedWith(compareByDescending<Airport> { it.iata in favorites }.thenBy { it.iata })
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.78f)
            .background(palette.groupedBackground)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "选择机场雷达",
            color = palette.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp, bottom = 3.dp)
        )
        Text(
            text = "点按右侧星标关注机场，即可接收该机场未来几天的稀有计划降落提醒",
            color = palette.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        // Apple-style minimalist search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface)
                .border(0.5.dp, palette.hairline, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索机场名、城市、三字码或四字码 (如 PVG / ZBAA)",
                        color = palette.textTertiary,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(0.5.dp, palette.hairline, RoundedCornerShape(16.dp))
        ) {
            items(filtered, key = { it.iata }) { airport ->
                val isSelected = airport.iata.equals(selectedIata, ignoreCase = true)
                val isFav = airport.iata in favorites
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(airport) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = airport.nameCn,
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${airport.iata} · ${airport.icao}",
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "已选中",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }

                    IconButton(
                        onClick = { onToggleFavorite(airport.iata) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "收藏",
                            tint = if (isFav) palette.legendary else palette.textTertiary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                AppleHairline()
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
