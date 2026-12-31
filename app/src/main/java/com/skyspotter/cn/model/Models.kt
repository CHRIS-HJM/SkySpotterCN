package com.skyspotter.cn.model

enum class ThemeMode(val label: String) {
    LIGHT("浅色"),
    DARK("纯黑"),
    SYSTEM("跟随系统")
}

enum class RarityTier(
    val rank: Int,
    val label: String,
    val shortLabel: String,
    val lightArgb: Int,
    val darkArgb: Int
) {
    COMMON(0, "普通", "普通", 0xFFAEAEB2.toInt(), 0xFF636366.toInt()),
    RARE(1, "稀有", "稀有", 0xFF007AFF.toInt(), 0xFF0A84FF.toInt()),
    EPIC(2, "史诗", "史诗", 0xFFAF52DE.toInt(), 0xFFBF5AF2.toInt()),
    LEGENDARY(3, "传奇", "传奇", 0xFFC98A00.toInt(), 0xFFFFD60A.toInt());

    fun colorInt(isDark: Boolean): Int = if (isDark) darkArgb else lightArgb
}

enum class AircraftSilhouette {
    QUAD_OR_WIDE,
    NARROW,
    CARGO,
    BIZJET
}

enum class MapSourceType(
    val label: String,
    val subtitle: String,
    val usesGcj02: Boolean
) {
    MINIMAL("极简雷达", "免配置，随浅色/纯黑主题自动切换", false),
    AMAP_STD("高德地图", "中文路网与机场详图，自动火星坐标纠偏", true),
    AMAP_SAT("高德卫星", "俯瞰跑道与停机坪，适合拍机对照", true),
    OSM("OpenStreetMap", "标准开源矢量地图", false),
    CUSTOM_XYZ("自定义瓦片 (XYZ)", "进阶玩家自定义地图瓦片 URL", false)
}

enum class BuiltinSound(val id: String, val label: String) {
    CABIN_CHIME("chime_cabin", "客舱叮咚"),
    RADAR_PING("radar_ping", "雷达脉冲"),
    GLASS_DROP("glass_drop", "清脆玻璃"),
    SOFT_PULSE("soft_pulse", "轻柔脉冲"),
    SILENT("silent", "仅震动/静音")
}

enum class RadarFocusMode(val label: String) {
    AIRPORT("机场雷达"),
    NEARBY("我的附近")
}

data class Airport(
    val iata: String,
    val icao: String,
    val nameCn: String,
    val cityCn: String,
    val lat: Double,
    val lon: Double,
    val primaryRunwayHeading: Double // degrees true, e.g. 360/180
)

data class RarityAssessment(
    val tier: RarityTier,
    val tagTitle: String?, // e.g., "东航进博号彩绘" or "四发巨无霸 A380"
    val reason: String,
    val isWatchedMatch: Boolean = false
)

data class Aircraft(
    val hex: String,
    val callsign: String,
    val registration: String,
    val typeCode: String,
    val typeDescription: String,
    val lat: Double,
    val lon: Double,
    val altitudeFeet: Int,
    val groundSpeedKnots: Double,
    val trackDegrees: Double,
    val verticalRateFpm: Int,
    val originIata: String? = null,
    val destIata: String? = null,
    val rarity: RarityAssessment,
    val silhouette: AircraftSilhouette,
    val distanceToFocusKm: Double = 0.0,
    val bearingFromFocusDeg: Double = 0.0,
    val isApproachingFocus: Boolean = false,
    val etaMinutesToFocus: Int? = null,
    val progressPercent: Int? = null,
    val isSimulated: Boolean = false,
    val lastUpdatedMs: Long = System.currentTimeMillis()
) {
    val altitudeMeters: Int get() = (altitudeFeet * 0.3048).toInt()
    val groundSpeedKmh: Int get() = (groundSpeedKnots * 1.852).toInt()
    val displayTitle: String
        get() = rarity.tagTitle ?: buildString {
            if (typeCode.isNotBlank()) append(typeCode)
            if (registration.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(registration)
            }
            if (isEmpty()) append(callsign.ifBlank { hex.uppercase() })
        }

    val routeText: String
        get() = when {
            !originIata.isNullOrBlank() && !destIata.isNullOrBlank() -> "$originIata → $destIata"
            !destIata.isNullOrBlank() -> "飞往 $destIata"
            isApproachingFocus -> "进近中"
            else -> "航路飞行"
        }
}

data class TrailPoint(val lat: Double, val lon: Double)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val mapSource: MapSourceType = MapSourceType.MINIMAL,
    val customTileUrl: String = "",
    val customTileUsesGcj02: Boolean = false,
    val focusMode: RadarFocusMode = RadarFocusMode.AIRPORT,
    val selectedAirportIata: String = "PVG",
    val favoriteAirports: Set<String> = setOf("PVG", "PEK", "CAN", "TFU", "HKG"),
    val minDisplayTier: RarityTier = RarityTier.COMMON,
    val hideCommonAircraft: Boolean = false,
    val showAircraftLabels: Boolean = true,
    val showFlightTrails: Boolean = true,
    val showRunwayLines: Boolean = true,
    val showRangeRings: Boolean = true,
    val arrivalsOnlyFilter: Boolean = false,
    val backgroundLockScreenCard: Boolean = true,
    val alertsEnabled: Boolean = true,
    val minAlertTier: RarityTier = RarityTier.EPIC,
    val nearbyAlertRadiusKm: Int = 30,
    val arrivalAlertEtaMinutes: Int = 25,
    val legendarySoundUri: String = BuiltinSound.CABIN_CHIME.id,
    val epicSoundUri: String = BuiltinSound.RADAR_PING.id,
    val rareSoundUri: String = BuiltinSound.GLASS_DROP.id,
    val customSoundLabels: Map<String, String> = emptyMap(),
    val watchedIdentifiers: Set<String> = setOf("B-919A", "B-2002", "B-2006"),
    val demoSimulationMode: Boolean = false,
    val customAdsbEndpoint: String = ""
)
