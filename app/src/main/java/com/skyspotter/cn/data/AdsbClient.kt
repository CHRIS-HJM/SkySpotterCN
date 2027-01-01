package com.skyspotter.cn.data

import com.skyspotter.cn.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class FetchResult(
    val aircraft: List<Aircraft>,
    val sourceLabel: String,
    val errorMessage: String? = null
)

class AdsbClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private var simStartMs = System.currentTimeMillis()

    suspend fun fetchAircraft(
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier> = emptyMap(),
        demoSimulation: Boolean,
        customEndpoint: String = ""
    ): FetchResult = withContext(Dispatchers.IO) {
        if (demoSimulation) {
            return@withContext FetchResult(
                aircraft = generateSimulatedAircraft(centerLat, centerLon, focusAirport, watchedIdentifiers, customRarityOverrides),
                sourceLabel = "模拟雷达演练"
            )
        }

        // 1. User custom ADS-B endpoint takes priority if configured
        if (customEndpoint.isNotBlank()) {
            val customRes = fetchFromAdsbExchangeStyle(
                label = "自定义源",
                url = customEndpoint
                    .replace("{lat}", String.format(Locale.US, "%.4f", centerLat))
                    .replace("{lon}", String.format(Locale.US, "%.4f", centerLon))
                    .replace("{dist}", "200"),
                centerLat = centerLat,
                centerLon = centerLon,
                focusAirport = focusAirport,
                watchedIdentifiers = watchedIdentifiers,
                customRarityOverrides = customRarityOverrides
            )
            if (customRes != null && customRes.aircraft.isNotEmpty()) {
                return@withContext customRes
            }
        }

        // 2. Primary fast China-wide source (includes ground airport aircraft, airline ICAO, & full routes)
        val fr24Res = fetchFromFr24(centerLat, centerLon, focusAirport, watchedIdentifiers, customRarityOverrides)
        if (fr24Res != null) {
            return@withContext fr24Res
        }

        // 3. Fallback: opendata.adsb.fi
        val adsbFiRes = fetchFromAdsbExchangeStyle(
            label = "adsb.fi",
            url = String.format(
                Locale.US,
                "https://opendata.adsb.fi/api/v2/lat/%.4f/lon/%.4f/dist/220",
                centerLat,
                centerLon
            ),
            centerLat = centerLat,
            centerLon = centerLon,
            focusAirport = focusAirport,
            watchedIdentifiers = watchedIdentifiers,
            customRarityOverrides = customRarityOverrides
        )
        if (adsbFiRes != null) {
            return@withContext adsbFiRes
        }

        FetchResult(
            aircraft = emptyList(),
            sourceLabel = "离线",
            errorMessage = "当前网络暂无法连接实时雷达数据源"
        )
    }

    private fun fetchFromFr24(
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier>
    ): FetchResult? {
        return try {
            val latDelta = 1.9
            val lonDelta = (1.9 / max(0.35, cos(Math.toRadians(centerLat)))).coerceAtMost(3.2)
            val north = (centerLat + latDelta).coerceAtMost(85.0)
            val south = (centerLat - latDelta).coerceAtLeast(-85.0)
            val west = (centerLon - lonDelta).coerceAtLeast(-180.0)
            val east = (centerLon + lonDelta).coerceAtMost(180.0)

            val bounds = String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", north, south, west, east)
            val url = "https://data-cloud.flightradar24.com/zones/fcgi/feed.js" +
                "?bounds=$bounds&faa=1&satellite=1&mlat=1&flarm=1&adsb=1&gnd=1&air=1&vehicles=0&estimated=1&gliders=0&stats=0"

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                .header("Accept", "application/json")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val root = JSONObject(body)
                val list = mutableListOf<Aircraft>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val arr = root.optJSONArray(key) ?: continue
                    if (arr.length() < 15) continue
                    parseFr24Array(key, arr, centerLat, centerLon, focusAirport, watchedIdentifiers, customRarityOverrides)?.let {
                        list.add(it)
                    }
                }
                FetchResult(
                    aircraft = sortAircraft(list),
                    sourceLabel = "实时雷达"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseFr24Array(
        fr24Key: String,
        arr: JSONArray,
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier>
    ): Aircraft? {
        val lat = arr.optDouble(1, Double.NaN)
        val lon = arr.optDouble(2, Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return null

        val hex = arr.optString(0, "").ifBlank { fr24Key }.lowercase()
        val track = arr.optDouble(3, 0.0).let { if (it.isNaN()) 0.0 else it }
        val altFeet = arr.optInt(4, 0).coerceAtLeast(0)
        val gs = arr.optDouble(5, 0.0).let { if (it.isNaN()) 0.0 else it }
        val typeCode = arr.optString(8, "").trim().uppercase()
        val reg = arr.optString(9, "").trim().uppercase()
        val origin = arr.optString(11, "").trim().uppercase().takeIf { it.isNotEmpty() }
        val dest = arr.optString(12, "").trim().uppercase().takeIf { it.isNotEmpty() }
        val flightNum = arr.optString(13, "").trim().uppercase().takeIf { it.isNotEmpty() }
        val onGround = arr.optInt(14, 0) == 1 || (altFeet == 0 && gs < 140.0)
        val vRate = arr.optInt(15, 0)
        val callsign = arr.optString(16, "").trim().uppercase().ifBlank { flightNum.orEmpty() }
        val airlineIcao = if (arr.length() > 18) arr.optString(18, "").trim().uppercase().takeIf { it.isNotEmpty() } else null

        // Exclude airport ground vehicles / towers
        if (typeCode == "GRND" || typeCode == "TWR" || typeCode == "SERV") return null

        return buildAircraftModel(
            hex = hex,
            callsign = callsign,
            reg = reg,
            typeCode = typeCode,
            desc = RarityDatabase.modelNameFor(typeCode),
            airlineIcaoHint = airlineIcao,
            flightNumber = flightNum,
            fr24Id = fr24Key,
            dbFlags = 0,
            lat = lat,
            lon = lon,
            altFeet = altFeet,
            gs = gs,
            track = track,
            vRate = vRate,
            onGround = onGround,
            origin = origin,
            dest = dest,
            centerLat = centerLat,
            centerLon = centerLon,
            focusAirport = focusAirport,
            watchedIdentifiers = watchedIdentifiers,
            customRarityOverrides = customRarityOverrides
        )
    }

    private fun fetchFromAdsbExchangeStyle(
        label: String,
        url: String,
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier>
    ): FetchResult? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SkySpotterCN/1.4 (Android)")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val root = JSONObject(body)
                val arr = root.optJSONArray("aircraft") ?: root.optJSONArray("ac") ?: return null
                val list = mutableListOf<Aircraft>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseAdsbObject(obj, centerLat, centerLon, focusAirport, watchedIdentifiers, customRarityOverrides)?.let {
                        list.add(it)
                    }
                }
                FetchResult(aircraft = sortAircraft(list), sourceLabel = label)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAdsbObject(
        obj: JSONObject,
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier>
    ): Aircraft? {
        if (!obj.has("lat") || !obj.has("lon")) return null
        val lat = obj.optDouble("lat", Double.NaN)
        val lon = obj.optDouble("lon", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return null

        val hex = obj.optString("hex", "").lowercase()
        val callsign = obj.optString("flight", "").trim().uppercase()
        val reg = obj.optString("r", "").trim().uppercase()
        val typeCode = obj.optString("t", "").trim().uppercase()
        val desc = obj.optString("desc", "").trim()
        val dbFlags = obj.optInt("dbFlags", 0)
        if (typeCode == "GRND" || typeCode == "TWR" || typeCode == "SERV") return null

        val altRaw = obj.opt("alt_baro")
        val isGroundStr = altRaw is String && altRaw.equals("ground", ignoreCase = true)
        val altFeet = when (altRaw) {
            is Number -> altRaw.toInt()
            is String -> if (isGroundStr) 0 else altRaw.toIntOrNull() ?: 0
            else -> obj.optInt("alt_geom", 0)
        }.coerceAtLeast(0)

        val gs = obj.optDouble("gs", 0.0).let { if (it.isNaN()) 0.0 else it }
        val track = obj.optDouble("track", obj.optDouble("true_heading", 0.0)).let {
            if (it.isNaN()) 0.0 else it
        }
        val baroRate = obj.optInt("baro_rate", obj.optInt("geom_rate", 0))
        val onGround = isGroundStr || (altFeet == 0 && gs < 140.0)

        return buildAircraftModel(
            hex = hex,
            callsign = callsign,
            reg = reg,
            typeCode = typeCode,
            desc = desc.ifBlank { RarityDatabase.modelNameFor(typeCode) },
            airlineIcaoHint = null,
            flightNumber = null,
            fr24Id = null,
            dbFlags = dbFlags,
            lat = lat,
            lon = lon,
            altFeet = altFeet,
            gs = gs,
            track = track,
            vRate = baroRate,
            onGround = onGround,
            origin = null,
            dest = null,
            centerLat = centerLat,
            centerLon = centerLon,
            focusAirport = focusAirport,
            watchedIdentifiers = watchedIdentifiers,
            customRarityOverrides = customRarityOverrides
        )
    }

    private fun buildAircraftModel(
        hex: String,
        callsign: String,
        reg: String,
        typeCode: String,
        desc: String,
        airlineIcaoHint: String?,
        flightNumber: String?,
        fr24Id: String?,
        dbFlags: Int,
        lat: Double,
        lon: Double,
        altFeet: Int,
        gs: Double,
        track: Double,
        vRate: Int,
        onGround: Boolean,
        origin: String?,
        dest: String?,
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier>
    ): Aircraft {
        val distKm = CoordTransform.distanceKm(centerLat, centerLon, lat, lon)
        val bearingFromCenter = CoordTransform.bearingDeg(centerLat, centerLon, lat, lon)
        val bearingToCenter = CoordTransform.bearingDeg(lat, lon, centerLat, centerLon)
        val headingDelta = CoordTransform.angleDiffDeg(track, bearingToCenter)

        val atFocusAirport = focusAirport != null && onGround && distKm <= 12.0
        val destMatchesFocus = focusAirport != null &&
            (dest.equals(focusAirport.iata, ignoreCase = true) || dest.equals(focusAirport.icao, ignoreCase = true))
        val origMatchesFocus = focusAirport != null &&
            (origin.equals(focusAirport.iata, ignoreCase = true) || origin.equals(focusAirport.icao, ignoreCase = true))

        val isHeadingIn = gs > 60.0 && headingDelta <= 40.0
        val isDescendingOrLow = vRate < -150 || (altFeet in 200..24000 && distKm < 180.0)
        val isApproaching = !onGround && focusAirport != null && (
            destMatchesFocus || (isHeadingIn && (isDescendingOrLow || distKm < 85.0) && altFeet > 50 && !origMatchesFocus)
            )

        val status = when {
            onGround && gs > 55.0 -> FlightStatus.TAKEOFF_ROLL
            onGround && gs >= 5.0 -> FlightStatus.TAXIING
            onGround -> FlightStatus.PARKED
            isApproaching -> FlightStatus.APPROACHING
            vRate > 350 || (origMatchesFocus && altFeet < 22000) -> FlightStatus.CLIMBING
            else -> FlightStatus.CRUISING
        }

        val airlineInfo = AirlineDatabase.resolveAirline(airlineIcaoHint, callsign, flightNumber, reg)
        val airlineName = AirlineDatabase.airlineDisplayName(airlineInfo, airlineIcaoHint, callsign)
        val isMilOrGov = AirlineDatabase.isMilitaryAircraft(dbFlags, airlineInfo, callsign, typeCode)
        val role = AirlineDatabase.resolveRole(dbFlags, airlineInfo, callsign, typeCode, reg, desc)

        val eta = if (isApproaching) estimateEtaMinutes(distKm, gs) else null
        val progress = if (isApproaching) estimateProgress(distKm) else null
        val rarity = RarityDatabase.assess(
            registration = reg,
            typeCode = typeCode,
            callsign = callsign,
            watchedIdentifiers = watchedIdentifiers,
            role = role,
            isMilitaryOrGov = isMilOrGov,
            customRarityOverrides = customRarityOverrides
        )
        val silhouette = RarityDatabase.classifySilhouette(typeCode, role)

        return Aircraft(
            hex = hex,
            callsign = callsign.ifBlank { reg.ifBlank { hex.uppercase() } },
            registration = reg,
            typeCode = typeCode,
            typeDescription = desc,
            airlineName = airlineName,
            airlineIcao = airlineInfo?.icao ?: airlineIcaoHint,
            flightNumber = flightNumber,
            role = role,
            fr24Id = fr24Id,
            lat = lat,
            lon = lon,
            altitudeFeet = altFeet,
            groundSpeedKnots = gs,
            trackDegrees = track,
            verticalRateFpm = vRate,
            originIata = origin,
            destIata = dest,
            onGround = onGround,
            status = status,
            rarity = rarity,
            silhouette = silhouette,
            distanceToFocusKm = distKm,
            bearingFromFocusDeg = bearingFromCenter,
            isApproachingFocus = isApproaching,
            isAtFocusAirport = atFocusAirport,
            etaMinutesToFocus = eta,
            progressPercent = progress
        )
    }

    private fun sortAircraft(list: List<Aircraft>): List<Aircraft> {
        return list.sortedWith(
            compareByDescending<Aircraft> { it.rarity.tier.rank }
                .thenBy { if (it.isAtFocusAirport) 0 else if (it.isApproachingFocus) 1 else 2 }
                .thenBy { it.etaMinutesToFocus ?: 9999 }
                .thenBy { it.distanceToFocusKm }
        )
    }

    private fun estimateEtaMinutes(distKm: Double, gsKnots: Double): Int {
        val effectiveKmh = max(280.0, min(850.0, gsKnots * 1.852 * 0.85))
        return max(1, ((distKm / effectiveKmh) * 60.0).roundToInt())
    }

    private fun estimateProgress(distKm: Double): Int {
        return (100 - ((distKm / 260.0) * 100.0).toInt()).coerceIn(8, 99)
    }

    private fun generateSimulatedAircraft(
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        customRarityOverrides: Map<String, RarityTier>
    ): List<Aircraft> {
        val elapsedSec = ((System.currentTimeMillis() - simStartMs) / 1000.0) % 900.0
        val destIata = focusAirport?.iata ?: "PVG"

        data class SimSeed(
            val hex: String,
            val callsign: String,
            val reg: String,
            val type: String,
            val airlineIcao: String,
            val origin: String,
            val dest: String?,
            val startBearing: Double,
            val startDistKm: Double,
            val speedKnots: Double,
            val startAltFt: Int,
            val approaching: Boolean,
            val onGround: Boolean = false
        )

        val seeds = listOf(
            // On-ground rare aircraft right at the airport (停场 / 滑行)
            SimSeed("simgnd1", "CCA932", "B-2485", "B748", "CCA", destIata, "LHR", 45.0, 0.8, 0.0, 0, false, onGround = true),
            SimSeed("simgnd2", "CES511", "B-2002", "B77W", "CES", destIata, "FRA", 180.0, 1.4, 18.0, 0, false, onGround = true),
            SimSeed("simgnd3", "CES9192", "B-919A", "C919", "CES", destIata, "PEK", 265.0, 1.9, 2.0, 0, false, onGround = true),
            // RED (MYTHIC) world-renowned ultra-rare heavy transport
            SimSeed("sim008", "ADB392F", "UR-82008", "A124", "ADB", "ALA", destIata, 282.0, 172.0, 390.0, 24500, true),
            // Approaching passenger & cargo rare aircraft (including 747-8F freighter to verify cargo vs passenger split)
            SimSeed("sim004", "CSC8881", "B-301D", "A359", "CSC", "TFU", destIata, 258.0, 52.0, 295.0, 8900, true),
            SimSeed("sim005", "UAE302", "A6-EUX", "A388", "UAE", "DXB", destIata, 235.0, 165.0, 445.0, 25800, true),
            SimSeed("sim006", "DKH1301", "B-1115", "B789", "DKH", "HEL", destIata, 355.0, 118.0, 405.0, 19400, true),
            SimSeed("sim007", "CLX794", "LX-VCM", "B748", "CLX", "LUX", destIata, 202.0, 82.0, 350.0, 14500, true),
            SimSeed("sim009", "N650GA", "N650GA", "GLF6", "", "HND", destIata, 82.0, 60.0, 310.0, 10400, true),
            SimSeed("sim010", "FDX5811", "N884FD", "B77F", "FDX", "ANC", destIata, 48.0, 120.0, 395.0, 18500, true),
            SimSeed("sim011", "CES5103", "B-6923", "A321", "CES", "HGH", destIata, 215.0, 38.0, 260.0, 6800, true),
            SimSeed("sim012", "CSZ9821", "B-1972", "B738", "CSZ", "SZX", "NKG", 165.0, 52.0, 430.0, 32100, false)
        )

        return sortAircraft(
            seeds.map { seed ->
                val curDist = when {
                    seed.onGround -> seed.startDistKm
                    seed.approaching -> {
                        val speedKmPerSec = (seed.speedKnots * 1.852) / 3600.0
                        val remain = seed.startDistKm - (elapsedSec * speedKmPerSec * 4.0)
                        if (remain < 5.0) seed.startDistKm else remain
                    }
                    else -> seed.startDistKm
                }
                val bearingFromCenter = if (seed.approaching || seed.onGround) seed.startBearing else (seed.startBearing + elapsedSec * 0.15) % 360.0
                val (lat, lon) = CoordTransform.destinationPoint(centerLat, centerLon, bearingFromCenter, curDist)
                val track = when {
                    seed.onGround -> focusAirport?.primaryRunwayHeading ?: 180.0
                    seed.approaching -> CoordTransform.bearingDeg(lat, lon, centerLat, centerLon)
                    else -> (seed.startBearing + 90.0) % 360.0
                }
                val altFt = when {
                    seed.onGround -> 0
                    seed.approaching -> (seed.startAltFt * (curDist / seed.startDistKm).coerceIn(0.12, 1.0)).toInt()
                    else -> seed.startAltFt
                }
                val vRate = if (seed.approaching) -1150 else 0
                buildAircraftModel(
                    hex = seed.hex,
                    callsign = seed.callsign,
                    reg = seed.reg,
                    typeCode = seed.type,
                    desc = RarityDatabase.modelNameFor(seed.type),
                    airlineIcaoHint = seed.airlineIcao.takeIf { it.isNotBlank() },
                    flightNumber = null,
                    fr24Id = null,
                    dbFlags = 0,
                    lat = lat,
                    lon = lon,
                    altFeet = altFt,
                    gs = seed.speedKnots,
                    track = track,
                    vRate = vRate,
                    onGround = seed.onGround,
                    origin = seed.origin,
                    dest = seed.dest,
                    centerLat = centerLat,
                    centerLon = centerLon,
                    focusAirport = focusAirport,
                    watchedIdentifiers = watchedIdentifiers,
                    customRarityOverrides = customRarityOverrides
                ).copy(isSimulated = true)
            }
        )
    }
}
