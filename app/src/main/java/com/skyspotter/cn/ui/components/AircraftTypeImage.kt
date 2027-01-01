package com.skyspotter.cn.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.data.AircraftPhotoLoader
import com.skyspotter.cn.model.RarityTier
import com.skyspotter.cn.ui.theme.LocalApplePalette

enum class AircraftVisualFamily(val badge: String, val familyNameCn: String) {
    A380("A380", "双层四发巨无霸"),
    B747("B747", "波音 747 空中皇后"),
    B777("B777", "波音 777 宽体双发"),
    B787("B787", "波音 787 梦想客机"),
    A350("A350", "空客 A350 墨镜侠"),
    A340("A340", "空客 A340 四发长机身"),
    A330("A330", "空客 A330 宽体"),
    C919("C919", "中国商飞 C919"),
    C909_TTAIL("C909", "尾吊 T 尾支线客机"),
    MD11_TRIJET("MD-11", "经典三发宽体"),
    BELUGA("BELUGA", "大白鲸特种运输机"),
    HEAVY_CARGO("AN-124", "上单翼重型运输机"),
    BIZJET("BIZJET", "公务机"),
    NARROW("JET", "常规民航客机");

    companion object {
        fun fromTypeCode(typeCode: String): AircraftVisualFamily {
            val tc = typeCode.trim().uppercase()
            return when {
                tc.startsWith("A38") -> A380
                tc.startsWith("B74") -> B747
                tc == "A3ST" || tc == "A337" || tc == "BLCF" -> BELUGA
                tc == "A124" || tc == "AN124" || tc == "A225" || tc == "IL76" -> HEAVY_CARGO
                tc == "MD11" || tc == "DC10" -> MD11_TRIJET
                tc.startsWith("A35") -> A350
                tc.startsWith("A34") || tc == "IL96" -> A340
                tc.startsWith("A33") || tc == "A306" -> A330
                tc.startsWith("B78") -> B787
                tc.startsWith("B77") || tc.startsWith("B76") -> B777
                tc.startsWith("C91") -> C919
                tc.startsWith("C90") || tc.startsWith("ARJ") || tc == "AJ27" || tc.startsWith("CRJ") -> C909_TTAIL
                tc in setOf("GL7T", "GLEX", "GLF6", "GLF5", "GA7C", "GA6C", "GA5C", "FA8X", "FA7X", "CL60", "CL35", "C68A", "E55P", "LJ75") -> BIZJET
                else -> NARROW
            }
        }
    }
}

/**
 * Dual-layer Apple-minimalist aircraft picture:
 * 1) Always renders a crisp side-profile technical illustration tailored to the aircraft family
 *    (zero broken images, works offline & in both Light and True Black modes).
 * 2) When [showOnlinePhoto] is true, asynchronously loads & caches the real aircraft photo
 *    and displays it seamlessly with a subtle scrim and model pill.
 */
@Composable
fun AircraftTypeVisual(
    typeCode: String,
    rarityTier: RarityTier,
    showOnlinePhoto: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    compact: Boolean = false
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current
    val family = remember(typeCode) { AircraftVisualFamily.fromTypeCode(typeCode) }
    val tierColor = palette.colorFor(rarityTier)
    val badgeText = typeCode.trim().uppercase().ifBlank { family.badge }

    var bitmap by remember(typeCode, showOnlinePhoto) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(typeCode, showOnlinePhoto) {
        if (showOnlinePhoto && typeCode.isNotBlank()) {
            bitmap = AircraftPhotoLoader.loadPhoto(context, typeCode)
        } else {
            bitmap = null
        }
    }

    val bgBrush = remember(palette.isDark, tierColor) {
        if (palette.isDark) {
            Brush.linearGradient(
                listOf(
                    Color(0xFF141416),
                    tierColor.copy(alpha = 0.14f),
                    Color(0xFF0A0A0C)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color(0xFFF6F7FA),
                    tierColor.copy(alpha = 0.11f),
                    Color(0xFFECEEF3)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgBrush)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(cornerRadius))
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = family.familyNameCn,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle bottom gradient scrim for clean badge legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.52f)
                            )
                        )
                    )
            )
        } else {
            // Crisp built-in side-profile vector aircraft illustration
            val fuselageColor = if (palette.isDark) Color(0xFFE5E5EA) else Color(0xFF1C1C1E)
            val detailColor = if (palette.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
            val windowColor = if (palette.isDark) Color(0xFF111113) else Color(0xFFF2F2F7)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 6.dp else 14.dp, vertical = if (compact) 5.dp else 8.dp)
            ) {
                drawAircraftSideProfile(
                    family = family,
                    fuselageColor = fuselageColor,
                    accentColor = tierColor,
                    detailColor = detailColor,
                    windowColor = windowColor
                )
            }
        }

        // Clean minimalist model badge
        if (!compact) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (loaded != null) Color.Black.copy(alpha = 0.62f)
                        else palette.surface.copy(alpha = 0.82f)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = badgeText,
                    color = if (loaded != null) Color.White else palette.textPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = family.familyNameCn,
                    color = if (loaded != null) Color.White.copy(alpha = 0.82f) else palette.textSecondary,
                    fontSize = 10.sp
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (loaded != null) Color.Black.copy(alpha = 0.65f)
                        else palette.surface.copy(alpha = 0.85f)
                    )
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badgeText.take(5),
                    color = if (loaded != null) Color.White else palette.textPrimary,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun DrawScope.drawAircraftSideProfile(
    family: AircraftVisualFamily,
    fuselageColor: Color,
    accentColor: Color,
    detailColor: Color,
    windowColor: Color
) {
    val w = size.width
    val h = size.height
    val baseY = h * 0.56f

    // Subtle ground horizon hairline
    drawLine(
        color = detailColor.copy(alpha = 0.22f),
        start = Offset(w * 0.06f, h * 0.82f),
        end = Offset(w * 0.94f, h * 0.82f),
        strokeWidth = 1.2f,
        cap = StrokeCap.Round
    )

    // 1. Vertical Tail Fin (drawn with rarity accent stripe)
    val tailPath = Path().apply {
        when (family) {
            AircraftVisualFamily.C909_TTAIL, AircraftVisualFamily.BIZJET -> {
                moveTo(w * 0.14f, baseY - h * 0.04f)
                lineTo(w * 0.08f, h * 0.18f)
                lineTo(w * 0.17f, h * 0.18f)
                lineTo(w * 0.25f, baseY - h * 0.04f)
                close()
            }
            AircraftVisualFamily.A380 -> {
                moveTo(w * 0.12f, baseY - h * 0.08f)
                lineTo(w * 0.05f, h * 0.10f)
                lineTo(w * 0.17f, h * 0.10f)
                lineTo(w * 0.28f, baseY - h * 0.08f)
                close()
            }
            AircraftVisualFamily.HEAVY_CARGO -> {
                moveTo(w * 0.12f, baseY - h * 0.06f)
                lineTo(w * 0.07f, h * 0.11f)
                lineTo(w * 0.18f, h * 0.11f)
                lineTo(w * 0.26f, baseY - h * 0.06f)
                close()
            }
            else -> {
                moveTo(w * 0.13f, baseY - h * 0.04f)
                lineTo(w * 0.06f, h * 0.16f)
                lineTo(w * 0.16f, h * 0.16f)
                lineTo(w * 0.26f, baseY - h * 0.04f)
                close()
            }
        }
    }
    drawPath(tailPath, color = accentColor)

    // T-tail horizontal stabilizer for C909 & Bizjet
    if (family == AircraftVisualFamily.C909_TTAIL || family == AircraftVisualFamily.BIZJET) {
        drawRoundRect(
            color = fuselageColor,
            topLeft = Offset(w * 0.05f, h * 0.16f),
            size = Size(w * 0.15f, h * 0.05f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }

    // 2. Fuselage Silhouette tailored to aircraft family
    val fusePath = Path().apply {
        when (family) {
            AircraftVisualFamily.A380 -> {
                // Full-length tall double-decker fuselage
                moveTo(w * 0.12f, baseY + h * 0.02f)
                lineTo(w * 0.22f, baseY - h * 0.16f)
                lineTo(w * 0.80f, baseY - h * 0.16f)
                quadraticTo(w * 0.93f, baseY - h * 0.12f, w * 0.94f, baseY + h * 0.02f)
                quadraticTo(w * 0.92f, baseY + h * 0.10f, w * 0.80f, baseY + h * 0.10f)
                lineTo(w * 0.24f, baseY + h * 0.10f)
                close()
            }
            AircraftVisualFamily.B747 -> {
                // Iconic 747 upper-deck hump!
                moveTo(w * 0.10f, baseY)
                lineTo(w * 0.22f, baseY - h * 0.10f)
                lineTo(w * 0.57f, baseY - h * 0.10f)
                quadraticTo(w * 0.62f, baseY - h * 0.18f, w * 0.68f, baseY - h * 0.18f)
                lineTo(w * 0.81f, baseY - h * 0.18f)
                quadraticTo(w * 0.90f, baseY - h * 0.13f, w * 0.95f, baseY + h * 0.02f)
                quadraticTo(w * 0.92f, baseY + h * 0.09f, w * 0.80f, baseY + h * 0.09f)
                lineTo(w * 0.24f, baseY + h * 0.09f)
                close()
            }
            AircraftVisualFamily.BELUGA -> {
                // Massive Beluga forehead cargo bay hump
                moveTo(w * 0.12f, baseY)
                lineTo(w * 0.23f, baseY - h * 0.18f)
                quadraticTo(w * 0.55f, baseY - h * 0.29f, w * 0.84f, baseY - h * 0.22f)
                quadraticTo(w * 0.92f, baseY - h * 0.12f, w * 0.94f, baseY + h * 0.03f)
                lineTo(w * 0.82f, baseY + h * 0.09f)
                lineTo(w * 0.24f, baseY + h * 0.09f)
                close()
            }
            AircraftVisualFamily.HEAVY_CARGO -> {
                // An-124 / Il-76 thick high-wing freighter fuselage
                moveTo(w * 0.11f, baseY - h * 0.04f)
                lineTo(w * 0.24f, baseY - h * 0.16f)
                lineTo(w * 0.81f, baseY - h * 0.16f)
                quadraticTo(w * 0.93f, baseY - h * 0.10f, w * 0.94f, baseY + h * 0.05f)
                lineTo(w * 0.82f, baseY + h * 0.11f)
                lineTo(w * 0.28f, baseY + h * 0.11f)
                close()
            }
            AircraftVisualFamily.A340 -> {
                // Extra long slender fuselage
                moveTo(w * 0.08f, baseY)
                lineTo(w * 0.18f, baseY - h * 0.08f)
                lineTo(w * 0.85f, baseY - h * 0.08f)
                quadraticTo(w * 0.95f, baseY - h * 0.05f, w * 0.96f, baseY + h * 0.02f)
                quadraticTo(w * 0.93f, baseY + h * 0.08f, w * 0.84f, baseY + h * 0.08f)
                lineTo(w * 0.20f, baseY + h * 0.08f)
                close()
            }
            AircraftVisualFamily.BIZJET -> {
                // Compact sleek business jet
                moveTo(w * 0.16f, baseY)
                lineTo(w * 0.26f, baseY - h * 0.08f)
                lineTo(w * 0.77f, baseY - h * 0.08f)
                quadraticTo(w * 0.91f, baseY - h * 0.03f, w * 0.92f, baseY + h * 0.03f)
                lineTo(w * 0.78f, baseY + h * 0.07f)
                lineTo(w * 0.26f, baseY + h * 0.07f)
                close()
            }
            else -> {
                // Modern widebody / C919 / narrowbody sleek fuselage
                val halfThick = when (family) {
                    AircraftVisualFamily.B777, AircraftVisualFamily.B787, AircraftVisualFamily.A350, AircraftVisualFamily.A330, AircraftVisualFamily.MD11_TRIJET -> h * 0.105f
                    else -> h * 0.09f
                }
                moveTo(w * 0.11f, baseY)
                lineTo(w * 0.22f, baseY - halfThick)
                lineTo(w * 0.81f, baseY - halfThick)
                quadraticTo(w * 0.93f, baseY - halfThick * 0.45f, w * 0.94f, baseY + halfThick * 0.25f)
                quadraticTo(w * 0.92f, baseY + halfThick * 0.85f, w * 0.80f, baseY + halfThick * 0.85f)
                lineTo(w * 0.23f, baseY + halfThick * 0.85f)
                close()
            }
        }
    }
    drawPath(fusePath, color = fuselageColor)

    // MD-11 iconic #2 tail-mounted engine nacelle!
    if (family == AircraftVisualFamily.MD11_TRIJET) {
        drawRoundRect(
            color = detailColor,
            topLeft = Offset(w * 0.12f, baseY - h * 0.22f),
            size = Size(w * 0.14f, h * 0.10f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }

    // 3. Cockpit Window (A350 distinctive dark mask!)
    val cockpitY = when (family) {
        AircraftVisualFamily.B747 -> baseY - h * 0.15f
        AircraftVisualFamily.A380 -> baseY - h * 0.07f
        else -> baseY - h * 0.06f
    }
    drawRoundRect(
        color = if (family == AircraftVisualFamily.A350) Color(0xFF0A0A0D) else windowColor,
        topLeft = Offset(w * 0.83f, cockpitY),
        size = Size(w * 0.065f, h * 0.048f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Cabin window hairline stripe (double row for A380!)
    val winStartX = w * 0.28f
    val winEndX = w * 0.78f
    if (family == AircraftVisualFamily.A380) {
        drawLine(
            color = windowColor.copy(alpha = 0.75f),
            start = Offset(winStartX, baseY - h * 0.095f),
            end = Offset(winEndX, baseY - h * 0.095f),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = windowColor.copy(alpha = 0.75f),
            start = Offset(winStartX, baseY - h * 0.02f),
            end = Offset(winEndX + w * 0.02f, baseY - h * 0.02f),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    } else if (family != AircraftVisualFamily.BELUGA && family != AircraftVisualFamily.HEAVY_CARGO) {
        drawLine(
            color = windowColor.copy(alpha = 0.7f),
            start = Offset(winStartX, baseY - h * 0.03f),
            end = Offset(winEndX, baseY - h * 0.03f),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }

    // 4. Wing & Engines (high-wing vs low-wing, 2 vs 4 vs rear-mounted engines)
    val wingY = if (family == AircraftVisualFamily.HEAVY_CARGO) baseY - h * 0.13f else baseY + h * 0.05f
    val wingPath = Path().apply {
        moveTo(w * 0.42f, wingY)
        lineTo(w * 0.63f, wingY)
        lineTo(w * 0.50f, wingY + h * 0.09f)
        lineTo(w * 0.36f, wingY + h * 0.09f)
        close()
    }
    drawPath(wingPath, color = detailColor)

    // Engine nacelles
    when (family) {
        AircraftVisualFamily.A380, AircraftVisualFamily.B747, AircraftVisualFamily.A340, AircraftVisualFamily.HEAVY_CARGO -> {
            // Quad-jet: 2 visible engines on near wing side
            val engY = if (family == AircraftVisualFamily.HEAVY_CARGO) wingY + h * 0.06f else baseY + h * 0.09f
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(w * 0.52f, engY),
                size = Size(w * 0.11f, h * 0.085f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = detailColor,
                topLeft = Offset(w * 0.40f, engY + h * 0.02f),
                size = Size(w * 0.095f, h * 0.072f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
        AircraftVisualFamily.C909_TTAIL, AircraftVisualFamily.BIZJET -> {
            // Rear-mounted fuselage engine
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(w * 0.24f, baseY - h * 0.06f),
                size = Size(w * 0.11f, h * 0.075f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
        else -> {
            // Twin-jet under-wing engine
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(w * 0.49f, baseY + h * 0.09f),
                size = Size(w * 0.12f, h * 0.088f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
}
