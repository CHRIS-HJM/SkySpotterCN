package com.skyspotter.cn.data

import com.skyspotter.cn.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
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
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    // Cache callsign -> (originIata, destIata)
    private val routeCache = ConcurrentHashMap<String, Pair<String?, String?>>()
    private var simStartMs = System.currentTimeMillis()

    suspend fun fetchAircraft(
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>,
        demoSimulation: Boolean,
        customEndpoint: String = ""
    ): FetchResult = withContext(Dispatchers.IO) {
        if (demoSimulation) {
            return@withContext FetchResult(
                aircraft = generateSimulatedAircraft(centerLat, centerLon, focusAirport, watchedIdentifiers),
                sourceLabel = "模拟雷达演练"
            )
        }

        val radiusNm = 200 // ~370km wide scan for airport arrivals
        val urls = buildList {
            if (customEndpoint.isNotBlank()) {
                val resolved = customEndpoint
                    .replace("{lat}", "%.4f".format(centerLat))
                    .replace("{lon}", "%.4f".format(centerLon))
                    .replace("{dist}", radiusNm.toString())
                add("自定义源" to resolved)
            }
            add("adsb.fi" to "https://opendata.adsb.fi/api/v2/lat/%.4f/lon/%.4f/dist/%d".format(centerLat, centerLon, radiusNm))
            add("adsb.lol" to "https://api.adsb.lol/v2/point/%.4f/%.4f/%d".format(centerLat, centerLon, radiusNm))
        }

        var lastErr: String? = null
        val merged = LinkedHashMap<String, JSONObject>()
        val usedSources = mutableListOf<String>()

        for ((label, url) in urls) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "SkySpotterCN/1.0 (Android)")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bodyStr = resp.body?.string().orEmpty()
                        val root = JSONObject(bodyStr)
                        val arr = root.optJSONArray("aircraft") ?: root.optJSONArray("ac")
                        if (arr != null) {
                            usedSources.add(label)
                            for (i in 0 until arr.length()) {
                                val item = arr.optJSONObject(i) ?: continue
                                val hex = item.optString("hex", "").lowercase()
                                if (hex.isNotBlank() && !merged.containsKey(hex)) {
                                    merged[hex] = item
                                }
                            }
                        }
                    } else {
                        lastErr = "$label HTTP ${resp.code}"
                    }
                }
                // If primary source gave solid coverage, stop early to stay fast & polite
                if (merged.size >= 15) break
            } catch (e: Exception) {
                lastErr = "$label: ${e.message ?: "连接失败"}"
            }
        }

        if (usedSources.isEmpty()) {
            return@withContext FetchResult(
                aircraft = emptyList(),
                sourceLabel = "离线",
                errorMessage = lastErr ?: "无法连接实时 ADS-B 数据源"
            )
        }

        val parsedRaw = merged.values.mapNotNull { obj ->
            parseAdsbObject(obj, centerLat, centerLon, focusAirport, watchedIdentifiers)
        }

        // Lookup routes for rare+ aircraft whose routes aren't cached yet (max 12 per cycle)
        enrichRoutesAsync(parsedRaw.filter { it.rarity.tier.rank >= RarityTier.RARE.rank }.take(12))

        val enriched = parsedRaw.map { ac ->
            val cached = routeCache[ac.callsign]
            if (cached != null) {
                val confirmedArrival = focusAirport != null &&
                    (cached.second.equals(focusAirport.iata, ignoreCase = true) ||
                        cached.second.equals(focusAirport.icao, ignoreCase = true))
                val approaching = confirmedArrival || ac.isApproachingFocus
                val eta = if (approaching) estimateEtaMinutes(ac.distanceToFocusKm, ac.groundSpeedKnots) else ac.etaMinutesToFocus
                val prog = if (approaching) estimateProgress(ac.distanceToFocusKm) else ac.progressPercent
                ac.copy(
                    originIata = cached.first,
                    destIata = cached.second,
                    isApproachingFocus = approaching,
                    etaMinutesToFocus = eta,
                    progressPercent = prog
                )
            } else ac
        }.sortedWith(
            compareByDescending<Aircraft> { it.rarity.tier.rank }
                .thenBy { it.etaMinutesToFocus ?: 9999 }
                .thenBy { it.distanceToFocusKm }
        )

        FetchResult(
            aircraft = enriched,
            sourceLabel = usedSources.joinToString("+")
        )
    }

    private fun parseAdsbObject(
        obj: JSONObject,
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>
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

        if (!RarityDatabase.isCivilCompliant(dbFlags, callsign, typeCode)) return null

        val altRaw = obj.opt("alt_baro")
        val altFeet = when (altRaw) {
            is Number -> altRaw.toInt()
            is String -> if (altRaw == "ground") 0 else altRaw.toIntOrNull() ?: 0
            else -> obj.optInt("alt_geom", 0)
        }.coerceAtLeast(0)

        val gs = obj.optDouble("gs", 0.0).let { if (it.isNaN()) 0.0 else it }
        val track = obj.optDouble("track", obj.optDouble("true_heading", 0.0)).let {
            if (it.isNaN()) 0.0 else it
        }
        val baroRate = obj.optInt("baro_rate", obj.optInt("geom_rate", 0))

        val distKm = CoordTransform.distanceKm(centerLat, centerLon, lat, lon)
        val bearingFromCenter = CoordTransform.bearingDeg(centerLat, centerLon, lat, lon)
        val bearingToCenter = CoordTransform.bearingDeg(lat, lon, centerLat, centerLon)
        val headingDelta = CoordTransform.angleDiffDeg(track, bearingToCenter)

        // Heuristic: heading roughly toward the focus airport & descending or low altitude
        val isHeadingIn = gs > 60.0 && headingDelta <= 38.0
        val isDescendingOrLow = baroRate < -150 || (altFeet in 200..24000 && distKm < 180.0)
        val isApproaching = focusAirport != null && isHeadingIn && (isDescendingOrLow || distKm < 90.0) && altFeet > 50

        val eta = if (isApproaching) estimateEtaMinutes(distKm, gs) else null
        val progress = if (isApproaching) estimateProgress(distKm) else null

        val rarity = RarityDatabase.assess(reg, typeCode, callsign, watchedIdentifiers)
        val silhouette = RarityDatabase.classifySilhouette(typeCode, callsign)

        return Aircraft(
            hex = hex,
            callsign = callsign.ifBlank { reg.ifBlank { hex.uppercase() } },
            registration = reg,
            typeCode = typeCode,
            typeDescription = desc,
            lat = lat,
            lon = lon,
            altitudeFeet = altFeet,
            groundSpeedKnots = gs,
            trackDegrees = track,
            verticalRateFpm = baroRate,
            rarity = rarity,
            silhouette = silhouette,
            distanceToFocusKm = distKm,
            bearingFromFocusDeg = bearingFromCenter,
            isApproachingFocus = isApproaching,
            etaMinutesToFocus = eta,
            progressPercent = progress
        )
    }

    private fun enrichRoutesAsync(candidates: List<Aircraft>) {
        val toQuery = candidates.filter { it.callsign.length >= 4 && !routeCache.containsKey(it.callsign) }
        if (toQuery.isEmpty()) return
        try {
            val planesArr = JSONArray()
            toQuery.forEach { ac ->
                planesArr.put(
                    JSONObject()
                        .put("callsign", ac.callsign)
                        .put("lat", ac.lat)
                        .put("lng", ac.lon)
                )
            }
            val body = JSONObject().put("planes", planesArr).toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url("https://api.adsb.lol/api/0/routeset")
                .header("User-Agent", "SkySpotterCN/1.0")
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val str = resp.body?.string().orEmpty()
                    if (str.startsWith("[")) {
                        val arr = JSONArray(str)
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val cs = o.optString("callsign", "").trim().uppercase()
                            val airports = o.optJSONArray("_airports")
                            if (cs.isNotBlank() && airports != null && airports.length() >= 2) {
                                val orig = airports.optJSONObject(0)?.optString("iata")
                                    ?.ifBlank { airports.optJSONObject(0)?.optString("icao") }
                                val dest = airports.optJSONObject(airports.length() - 1)?.optString("iata")
                                    ?.ifBlank { airports.optJSONObject(airports.length() - 1)?.optString("icao") }
                                routeCache[cs] = orig to dest
                            } else if (cs.isNotBlank()) {
                                routeCache[cs] = null to null
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Optional route enrichment; fail silently
        }
    }

    private fun estimateEtaMinutes(distKm: Double, gsKnots: Double): Int {
        val effectiveKmh = max(280.0, min(850.0, gsKnots * 1.852 * 0.85))
        return max(1, ((distKm / effectiveKmh) * 60.0).roundToInt())
    }

    private fun estimateProgress(distKm: Double): Int {
        // Approximate arrival corridor progress out of 320km approach scope
        return (100 - ((distKm / 320.0) * 100.0).toInt()).coerceIn(8, 99)
    }

    private fun generateSimulatedAircraft(
        centerLat: Double,
        centerLon: Double,
        focusAirport: Airport?,
        watchedIdentifiers: Set<String>
    ): List<Aircraft> {
        val elapsedSec = ((System.currentTimeMillis() - simStartMs) / 1000.0) % 900.0
        val destIata = focusAirport?.iata ?: "PVG"

        data class SimSeed(
            val hex: String,
            val callsign: String,
            val reg: String,
            val type: String,
            val origin: String,
            val dest: String?,
            val startBearing: Double,
            val startDistKm: Double,
            val speedKnots: Double,
            val startAltFt: Int,
            val approaching: Boolean
        )

        val seeds = listOf(
            SimSeed("sim001", "CES9191", "B-919A", "C919", "PEK", destIata, 332.0, 74.0, 320.0, 11800, true),
            SimSeed("sim002", "CES512", "B-2002", "B77W", "FRA", destIata, 295.0, 112.0, 380.0, 17200, true),
            SimSeed("sim003", "CCA931", "B-2485", "B748", "LHR", destIata, 18.0, 168.0, 420.0, 23600, true),
            SimSeed("sim004", "CSC8881", "B-301D", "A359", "TFU", destIata, 258.0, 56.0, 295.0, 8900, true),
            SimSeed("sim005", "UAE302", "A6-EUX", "A388", "DXB", destIata, 235.0, 195.0, 445.0, 26800, true),
            SimSeed("sim006", "DKH1301", "B-1115", "B789", "HEL", destIata, 355.0, 140.0, 405.0, 19400, true),
            SimSeed("sim007", "CSN3501", "B-2099", "B77W", "CAN", destIata, 202.0, 88.0, 350.0, 14500, true),
            SimSeed("sim008", "ADB392F", "UR-82008", "A124", "ALA", destIata, 282.0, 218.0, 390.0, 27500, true),
            SimSeed("sim009", "N650GA", "N650GA", "GLF6", "HND", destIata, 82.0, 64.0, 310.0, 10400, true),
            SimSeed("sim010", "FDX5811", "N884FD", "B77F", "ANC", destIata, 48.0, 128.0, 395.0, 18500, true),
            SimSeed("sim011", "CES5103", "B-8231", "A320", "HGH", destIata, 215.0, 42.0, 260.0, 6800, true),
            SimSeed("sim012", "CSZ9821", "B-1972", "B738", "SZX", "NKG", 165.0, 52.0, 430.0, 32100, false),
            SimSeed("sim013", "CQH8912", "B-6845", "A320", "XMN", "TAO", 122.0, 75.0, 415.0, 34100, false)
        )

        return seeds.map { seed ->
            val speedKmPerSec = (seed.speedKnots * 1.852) / 3600.0
            val movedKm = (elapsedSec * speedKmPerSec * 4.0) // slightly accelerated for clear visual feedback
            val curDist = if (seed.approaching) {
                val remain = seed.startDistKm - movedKm
                if (remain < 5.0) seed.startDistKm else remain
            } else {
                seed.startDistKm
            }

            val bearingFromCenter = if (seed.approaching) seed.startBearing else (seed.startBearing + elapsedSec * 0.15) % 360.0
            val (lat, lon) = CoordTransform.destinationPoint(centerLat, centerLon, bearingFromCenter, curDist)
            val track = if (seed.approaching) {
                CoordTransform.bearingDeg(lat, lon, centerLat, centerLon)
            } else {
                (seed.startBearing + 90.0) % 360.0
            }

            val altRatio = if (seed.approaching) (curDist / seed.startDistKm).coerceIn(0.12, 1.0) else 1.0
            val altFt = (seed.startAltFt * altRatio).toInt()
            val vRate = if (seed.approaching) -1150 else 0
            val rarity = RarityDatabase.assess(seed.reg, seed.type, seed.callsign, watchedIdentifiers)
            val eta = if (seed.approaching) estimateEtaMinutes(curDist, seed.speedKnots) else null
            val prog = if (seed.approaching) estimateProgress(curDist) else null

            Aircraft(
                hex = seed.hex,
                callsign = seed.callsign,
                registration = seed.reg,
                typeCode = seed.type,
                typeDescription = seed.type,
                lat = lat,
                lon = lon,
                altitudeFeet = altFt,
                groundSpeedKnots = seed.speedKnots,
                trackDegrees = track,
                verticalRateFpm = vRate,
                originIata = seed.origin,
                destIata = seed.dest,
                rarity = rarity,
                silhouette = RarityDatabase.classifySilhouette(seed.type, seed.callsign),
                distanceToFocusKm = curDist,
                bearingFromFocusDeg = bearingFromCenter,
                isApproachingFocus = seed.approaching,
                etaMinutesToFocus = eta,
                progressPercent = prog,
                isSimulated = true
            )
        }.sortedWith(
            compareByDescending<Aircraft> { it.rarity.tier.rank }
                .thenBy { it.etaMinutesToFocus ?: 9999 }
        )
    }
}
