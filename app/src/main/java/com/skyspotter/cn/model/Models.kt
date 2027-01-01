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
    COMMON(0, "常见", "常见", 0xFFAEAEB2.toInt(), 0xFF636366.toInt()),
    RARE(1, "少见", "少见", 0xFF007AFF.toInt(), 0xFF0A84FF.toInt()),
    EPIC(2, "稀有", "稀有", 0xFFAF52DE.toInt(), 0xFFBF5AF2.toInt()),
    LEGENDARY(3, "超级稀有", "超稀", 0xFFC98A00.toInt(), 0xFFFFD60A.toInt()),
    MYTHIC(4, "世界瞩目", "瞩目", 0xFFD70015.toInt(), 0xFFFF3B30.toInt());

    fun colorInt(isDark: Boolean): Int = if (isDark) darkArgb else lightArgb
}

enum class AircraftRole(val label: String, val shortLabel: String) {
    PASSENGER("客运", "客机"),
    CARGO("货运", "货机"),
    BIZJET("公务", "公务机"),
    GOVERNMENT_VIP("政要专机", "专机"),
    MILITARY("军用特种", "军机"),
    TEST_OR_SPECIAL("试飞/科研", "特种"),
    UNKNOWN("通用航空", "通航");

    fun toWeightScope(): RarityRoleScope = when (this) {
        PASSENGER, UNKNOWN -> RarityRoleScope.PASSENGER
        CARGO -> RarityRoleScope.CARGO
        BIZJET -> RarityRoleScope.BIZJET
        GOVERNMENT_VIP, MILITARY, TEST_OR_SPECIAL -> RarityRoleScope.SPECIAL
    }
}

enum class RarityRoleScope(val label: String) {
    PASSENGER("客机"),
    CARGO("货机"),
    BIZJET("公务机"),
    SPECIAL("军/专/特种")
}

object RarityOverrideKey {
    fun of(typeCode: String, scope: RarityRoleScope): String =
        "${typeCode.trim().uppercase()}|${scope.name}"

    fun parse(key: String): Pair<String, RarityRoleScope>? {
        val parts = key.split("|")
        if (parts.size != 2) return null
        val tc = parts[0].trim().uppercase()
        val scope = runCatching { RarityRoleScope.valueOf(parts[1]) }.getOrNull() ?: return null
        if (tc.isEmpty()) return null
        return tc to scope
    }
}

enum class AircraftSilhouette {
    QUAD_OR_WIDE,
    NARROW,
    CARGO,
    BIZJET
}

enum class FlightStatus(val label: String, val shortLabel: String) {
    PARKED("本场停场", "停场"),
    TAXIING("地面滑行", "滑行"),
    TAKEOFF_ROLL("起飞滑跑", "滑跑"),
    APPROACHING("进近降落", "进近"),
    CLIMBING("起飞爬升", "爬升"),
    CRUISING("空中过境", "巡航");

    val isOnGround: Boolean
        get() = this == PARKED || this == TAXIING || this == TAKEOFF_ROLL
}

enum class MapSourceType(
    val label: String,
    val subtitle: String,
    val usesGcj02: Boolean
) {
    AMAP_STD("高德地图（推荐）", "国内直连极速加载，纯黑模式自动切换深色雷达", true),
    AMAP_SAT("高德卫星", "俯瞰跑道与停机坪，适合拍机对照", true),
    MINIMAL("Carto 极简雷达", "海外极简矢量风格，随浅色/纯黑主题切换", false),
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
    val tagTitle: String?, // Official model / real livery title only (no cheesy nicknames)
    val reason: String,
    val isWatchedMatch: Boolean = false,
    val defaultTier: RarityTier = tier,
    val isCustomWeight: Boolean = false
)

data class Aircraft(
    val hex: String,
    val callsign: String,
    val registration: String,
    val typeCode: String,
    val typeDescription: String,
    val airlineName: String = "",
    val airlineIcao: String? = null,
    val flightNumber: String? = null,
    val role: AircraftRole = AircraftRole.PASSENGER,
    val fr24Id: String? = null,
    val lat: Double,
    val lon: Double,
    val altitudeFeet: Int,
    val groundSpeedKnots: Double,
    val trackDegrees: Double,
    val verticalRateFpm: Int,
    val originIata: String? = null,
    val destIata: String? = null,
    val onGround: Boolean = false,
    val status: FlightStatus = FlightStatus.CRUISING,
    val rarity: RarityAssessment,
    val silhouette: AircraftSilhouette,
    val distanceToFocusKm: Double = 0.0,
    val bearingFromFocusDeg: Double = 0.0,
    val isApproachingFocus: Boolean = false,
    val isAtFocusAirport: Boolean = false,
    val etaMinutesToFocus: Int? = null,
    val progressPercent: Int? = null,
    val isSimulated: Boolean = false,
    val lastUpdatedMs: Long = System.currentTimeMillis()
) {
    val altitudeMeters: Int get() = (altitudeFeet * 0.3048).toInt()
    val groundSpeedKmh: Int get() = (groundSpeedKnots * 1.852).toInt()
    val displayTitle: String
        get() = rarity.tagTitle ?: buildString {
            if (typeCode.isNotBlank()) append(RarityDatabase.modelNameFor(typeCode))
            if (registration.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(registration)
            }
            if (isEmpty()) append(callsign.ifBlank { hex.uppercase() })
        }

    val originAirportName: String?
        get() = AirportCatalog.nameForIata(originIata)

    val destAirportName: String?
        get() = AirportCatalog.nameForIata(destIata)

    val routeText: String
        get() {
            val origShort = originAirportName ?: originIata?.takeIf { it.isNotBlank() }
            val destShort = destAirportName ?: destIata?.takeIf { it.isNotBlank() }
            return when {
                origShort != null && destShort != null -> "$origShort → $destShort"
                destShort != null -> "飞往 $destShort"
                origShort != null -> "自 $origShort 起飞"
                else -> status.label
            }
        }
}

data class TrailPoint(val lat: Double, val lon: Double)

data class RareForecastItem(
    val id: String,
    val airportIata: String?,
    val airportNameCn: String,
    val aircraftTypeCode: String,
    val aircraftTitle: String,
    val registration: String? = null,
    val rarityTier: RarityTier,
    val plannedDateLabel: String,
    val daysUntilArrival: Int?,
    val conciseSummary: String,
    val sourceName: String,
    val sourceUrl: String? = null,
    val publishedAtMs: Long = System.currentTimeMillis(),
    val matchesFollowedAirport: Boolean = false,
    val matchesWatchedAircraft: Boolean = false,
    val isSimulated: Boolean = false
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val mapSource: MapSourceType = MapSourceType.AMAP_STD,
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
    val showOnlineAircraftPhotos: Boolean = true,
    val arrivalsOnlyFilter: Boolean = false,
    val backgroundLockScreenCard: Boolean = true,
    val alertsEnabled: Boolean = true,
    val minAlertTier: RarityTier = RarityTier.EPIC,
    val nearbyAlertRadiusKm: Int = 30,
    val arrivalAlertEtaMinutes: Int = 25,
    val forecastAlertsEnabled: Boolean = true,
    val forecastLeadDays: Int = 3,
    val mythicSoundUri: String = BuiltinSound.RADAR_PING.id,
    val legendarySoundUri: String = BuiltinSound.CABIN_CHIME.id,
    val epicSoundUri: String = BuiltinSound.RADAR_PING.id,
    val rareSoundUri: String = BuiltinSound.GLASS_DROP.id,
    val customSoundLabels: Map<String, String> = emptyMap(),
    val watchedIdentifiers: Set<String> = emptySet(),
    val customRarityOverrides: Map<String, RarityTier> = emptyMap(),
    val demoSimulationMode: Boolean = false,
    val customAdsbEndpoint: String = "",
    val customForecastFeedUrl: String = "",
    val autoCheckUpdates: Boolean = true,
    val skippedUpdateVersion: String = ""
)
