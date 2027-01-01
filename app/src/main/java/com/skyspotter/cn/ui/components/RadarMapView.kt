package com.skyspotter.cn.ui.components

import android.graphics.*
import android.view.MotionEvent
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.skyspotter.cn.data.CoordTransform
import com.skyspotter.cn.model.*
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.*

data class CameraCommand(
    val id: Long,
    val lat: Double,
    val lon: Double,
    val zoom: Double? = null
)

/**
 * Pre-computed render model so draw() runs with zero GC allocations at smooth 60 FPS.
 */
private data class RenderAircraft(
    val hex: String,
    val mapLat: Double,
    val mapLon: Double,
    val trackDeg: Float,
    val tier: RarityTier,
    val silhouette: AircraftSilhouette,
    val isSelected: Boolean,
    val onGround: Boolean,
    val label: String?
)

private data class RenderTrail(
    val hex: String,
    val tier: RarityTier,
    val isSelected: Boolean,
    val mapCoords: FloatArray // interleaved [lat0, lon0, lat1, lon1, ...]
)

@Composable
fun RadarMapView(
    modifier: Modifier = Modifier,
    isDark: Boolean,
    settings: AppSettings,
    focusAirport: Airport,
    userLat: Double?,
    userLon: Double?,
    aircraft: List<Aircraft>,
    trails: Map<String, List<TrailPoint>>,
    selectedHex: String?,
    cameraCommand: CameraCommand?,
    onSelectAircraft: (String?) -> Unit
) {
    val overlayState = remember { RadarOverlayHolder() }
    val lastAppliedTileKey = remember { mutableStateOf("") }
    val lastCameraId = remember { mutableStateOf(-1L) }
    val lastRenderVersion = remember { mutableStateOf(-1L) }

    val useGcj = when (settings.mapSource) {
        MapSourceType.AMAP_STD, MapSourceType.AMAP_SAT -> true
        MapSourceType.CUSTOM_XYZ -> settings.customTileUsesGcj02
        else -> false
    }

    // Pre-sort & pre-project map coordinates ONLY when radar data changes (not during map pan/zoom!)
    val renderSnapshot = remember(
        aircraft, trails, selectedHex, isDark, useGcj,
        settings.showAircraftLabels, settings.showFlightTrails,
        settings.showRunwayLines, settings.showRangeRings,
        settings.focusMode, focusAirport.iata, userLat, userLon
    ) {
        val centerLat = if (settings.focusMode == RadarFocusMode.NEARBY && userLat != null) userLat else focusAirport.lat
        val centerLon = if (settings.focusMode == RadarFocusMode.NEARBY && userLon != null) userLon else focusAirport.lon
        val (cLat, cLon) = toMapCoord(centerLat, centerLon, useGcj)
        val (apLat, apLon) = toMapCoord(focusAirport.lat, focusAirport.lon, useGcj)

        // Pre-compute range ring edge coordinates
        val ringEdges = if (settings.showRangeRings) {
            listOf(15.0, 40.0, 80.0).map { km ->
                val (eLat, eLon) = CoordTransform.destinationPoint(centerLat, centerLon, 90.0, km)
                val (meLat, meLon) = toMapCoord(eLat, eLon, useGcj)
                Triple(km.toInt(), meLat, meLon)
            }
        } else emptyList()

        // Pre-compute extended runway endpoint coordinates
        val runwayEnds = if (settings.showRunwayLines) {
            val hdg1 = focusAirport.primaryRunwayHeading
            val hdg2 = (hdg1 + 180.0) % 360.0
            listOf(hdg1, hdg2).map { hdg ->
                val (endLat, endLon) = CoordTransform.destinationPoint(focusAirport.lat, focusAirport.lon, hdg, 26.0)
                toMapCoord(endLat, endLon, useGcj)
            }
        } else emptyList()

        // Pre-sort aircraft once (lowest rarity first, selected on very top)
        val sortedAircraft = aircraft
            .sortedBy { it.rarity.tier.rank * 10 + (if (it.hex == selectedHex) 100 else 0) }
            .map { ac ->
                val (aLat, aLon) = toMapCoord(ac.lat, ac.lon, useGcj)
                val isSelected = ac.hex == selectedHex
                val showLabel = settings.showAircraftLabels &&
                    (ac.rarity.tier.rank >= RarityTier.RARE.rank || isSelected)
                val label = if (showLabel) {
                    buildString {
                        append(ac.typeCode.ifBlank { ac.registration.ifBlank { ac.callsign } })
                        if (ac.role == AircraftRole.CARGO) {
                            append(" 货")
                        } else if (ac.role == AircraftRole.MILITARY) {
                            append(" 军")
                        } else if (ac.role == AircraftRole.GOVERNMENT_VIP) {
                            append(" 专")
                        }
                        if (ac.registration.isNotBlank() && ac.typeCode.isNotBlank()) {
                            append(" ")
                            append(ac.registration)
                        }
                        when {
                            ac.onGround -> append(" · ${ac.status.shortLabel}")
                            ac.etaMinutesToFocus != null -> append(" · ${ac.etaMinutesToFocus}m")
                            else -> append(" · ${ac.status.shortLabel}")
                        }
                    }
                } else null

                RenderAircraft(
                    hex = ac.hex,
                    mapLat = aLat,
                    mapLon = aLon,
                    trackDeg = ac.trackDegrees.toFloat(),
                    tier = ac.rarity.tier,
                    silhouette = ac.silhouette,
                    isSelected = isSelected,
                    onGround = ac.onGround,
                    label = label
                )
            }

        // Pre-compute trail map coordinates (skip common trails when many aircraft to stay ultra smooth)
        val renderTrails = if (settings.showFlightTrails) {
            val highDensity = aircraft.size > 80
            aircraft.mapNotNull { ac ->
                if (ac.onGround) return@mapNotNull null
                if (highDensity && ac.rarity.tier == RarityTier.COMMON && ac.hex != selectedHex) return@mapNotNull null
                val pts = trails[ac.hex] ?: return@mapNotNull null
                if (pts.size < 2) return@mapNotNull null
                val coords = FloatArray(pts.size * 2)
                for (i in pts.indices) {
                    val (tLat, tLon) = toMapCoord(pts[i].lat, pts[i].lon, useGcj)
                    coords[i * 2] = tLat.toFloat()
                    coords[i * 2 + 1] = tLon.toFloat()
                }
                RenderTrail(ac.hex, ac.rarity.tier, ac.hex == selectedHex, coords)
            }
        } else emptyList()

        RenderSnapshot(
            version = System.nanoTime(),
            isDark = isDark,
            centerMapLat = cLat,
            centerMapLon = cLon,
            airportMapLat = apLat,
            airportMapLon = apLon,
            airportIata = focusAirport.iata,
            ringEdges = ringEdges,
            runwayEnds = runwayEnds,
            aircraft = sortedAircraft,
            trails = renderTrails,
            selected = sortedAircraft.firstOrNull { it.isSelected }
        )
    }

    overlayState.snapshot = renderSnapshot
    overlayState.onSelectAircraft = onSelectAircraft

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                minZoomLevel = 4.5
                maxZoomLevel = 16.5
                isTilesScaledToDpi = false
                isHorizontalMapRepetitionEnabled = false
                isVerticalMapRepetitionEnabled = false
                val (initLat, initLon) = toMapCoord(focusAirport.lat, focusAirport.lon, useGcj)
                controller.setZoom(9.2)
                controller.setCenter(GeoPoint(initLat, initLon))
                overlays.add(RadarCanvasOverlay(overlayState))
            }
        },
        update = { mapView ->
            // 1. Update tile source and OLED dark filter ONLY when theme or source changes
            val tileKey = "${settings.mapSource.name}|$isDark|${settings.customTileUrl}"
            if (lastAppliedTileKey.value != tileKey) {
                lastAppliedTileKey.value = tileKey
                mapView.setTileSource(createTileSource(settings, isDark))
                mapView.setBackgroundColor(if (isDark) Color.BLACK else Color.parseColor("#F2F2F7"))
                mapView.overlayManager.tilesOverlay.loadingBackgroundColor =
                    if (isDark) Color.BLACK else Color.parseColor("#F2F2F7")
                mapView.overlayManager.tilesOverlay.loadingLineColor =
                    if (isDark) Color.parseColor("#161618") else Color.parseColor("#E5E5EA")

                if (isDark && (settings.mapSource == MapSourceType.AMAP_STD || settings.mapSource == MapSourceType.OSM)) {
                    val matrix = ColorMatrix(
                        floatArrayOf(
                            -0.92f, 0f, 0f, 0f, 232f,
                            0f, -0.92f, 0f, 0f, 232f,
                            0f, 0f, -0.92f, 0f, 238f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    mapView.overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(matrix))
                } else {
                    mapView.overlayManager.tilesOverlay.setColorFilter(null)
                }
            }

            // 2. Apply explicit camera jump command
            if (cameraCommand != null && cameraCommand.id != lastCameraId.value) {
                lastCameraId.value = cameraCommand.id
                val (cLat, cLon) = toMapCoord(cameraCommand.lat, cameraCommand.lon, useGcj)
                val target = GeoPoint(cLat, cLon)
                cameraCommand.zoom?.let { mapView.controller.animateTo(target, it, 420L) }
                    ?: mapView.controller.animateTo(target)
            }

            // 3. Only redraw overlay when radar data snapshot actually changed
            if (lastRenderVersion.value != renderSnapshot.version) {
                lastRenderVersion.value = renderSnapshot.version
                mapView.postInvalidate()
            }
        }
    )
}

private fun toMapCoord(lat: Double, lon: Double, useGcj: Boolean): Pair<Double, Double> {
    return if (useGcj) CoordTransform.wgs84ToGcj02(lat, lon) else lat to lon
}

private fun createTileSource(settings: AppSettings, isDark: Boolean): OnlineTileSourceBase {
    return when (settings.mapSource) {
        MapSourceType.AMAP_STD -> object : OnlineTileSourceBase(
            "AMapStd", 1, 18, 256, ".png",
            arrayOf(
                "https://webrd01.is.autonavi.com/appmaptile",
                "https://webrd02.is.autonavi.com/appmaptile",
                "https://webrd03.is.autonavi.com/appmaptile",
                "https://webrd04.is.autonavi.com/appmaptile"
            )
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl?lang=zh_cn&size=1&scale=1&style=8&x=$x&y=$y&z=$z"
            }
        }
        MapSourceType.AMAP_SAT -> object : OnlineTileSourceBase(
            "AMapSat", 1, 18, 256, ".png",
            arrayOf(
                "https://webst01.is.autonavi.com/appmaptile",
                "https://webst02.is.autonavi.com/appmaptile",
                "https://webst03.is.autonavi.com/appmaptile",
                "https://webst04.is.autonavi.com/appmaptile"
            )
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl?style=6&x=$x&y=$y&z=$z"
            }
        }
        MapSourceType.MINIMAL -> {
            if (isDark) {
                XYTileSource(
                    "CartoDark",
                    0, 18, 256, ".png",
                    arrayOf(
                        "https://a.basemaps.cartocdn.com/dark_all/",
                        "https://b.basemaps.cartocdn.com/dark_all/",
                        "https://c.basemaps.cartocdn.com/dark_all/"
                    )
                )
            } else {
                XYTileSource(
                    "CartoLight",
                    0, 18, 256, ".png",
                    arrayOf(
                        "https://a.basemaps.cartocdn.com/light_all/",
                        "https://b.basemaps.cartocdn.com/light_all/",
                        "https://c.basemaps.cartocdn.com/light_all/"
                    )
                )
            }
        }
        MapSourceType.OSM -> TileSourceFactory.MAPNIK
        MapSourceType.CUSTOM_XYZ -> {
            val tmpl = settings.customTileUrl.trim()
            if (tmpl.startsWith("http") && tmpl.contains("{z}")) {
                object : OnlineTileSourceBase("CustomXYZ", 0, 18, 256, ".png", arrayOf(tmpl)) {
                    override fun getTileURLString(pMapTileIndex: Long): String {
                        val z = MapTileIndex.getZoom(pMapTileIndex)
                        val x = MapTileIndex.getX(pMapTileIndex)
                        val y = MapTileIndex.getY(pMapTileIndex)
                        return tmpl
                            .replace("{z}", z.toString())
                            .replace("{x}", x.toString())
                            .replace("{y}", y.toString())
                    }
                }
            } else {
                createTileSource(settings.copy(mapSource = MapSourceType.AMAP_STD), isDark)
            }
        }
    }
}

private data class RenderSnapshot(
    val version: Long = 0L,
    val isDark: Boolean = true,
    val centerMapLat: Double = 31.1443,
    val centerMapLon: Double = 121.8083,
    val airportMapLat: Double = 31.1443,
    val airportMapLon: Double = 121.8083,
    val airportIata: String = "PVG",
    val ringEdges: List<Triple<Int, Double, Double>> = emptyList(),
    val runwayEnds: List<Pair<Double, Double>> = emptyList(),
    val aircraft: List<RenderAircraft> = emptyList(),
    val trails: List<RenderTrail> = emptyList(),
    val selected: RenderAircraft? = null
)

private class RadarOverlayHolder {
    @Volatile
    var snapshot: RenderSnapshot = RenderSnapshot()
    var onSelectAircraft: (String?) -> Unit = {}
}

private class RadarCanvasOverlay(private val holder: RadarOverlayHolder) : Overlay() {
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val runwayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trackLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    // Reusable scratch objects (ZERO per-frame object allocations!)
    private val scratchGeo = GeoPoint(0.0, 0.0)
    private val scratchPt = Point()
    private val centerPt = Point()
    private val apPt = Point()
    private val scratchRect = RectF()
    private val scratchTrailPath = Path()

    // Pre-built unit-scale aircraft paths (scaled via canvas.scale instead of rebuilding paths!)
    private val widePath = buildBaseAircraftPath(AircraftSilhouette.QUAD_OR_WIDE)
    private val bizjetPath = buildBaseAircraftPath(AircraftSilhouette.BIZJET)
    private val narrowPath = buildBaseAircraftPath(AircraftSilhouette.NARROW)

    // Parallel primitive arrays for zero-allocation hit-testing
    private val hitHexes = ArrayList<String>(256)
    private var hitXs = FloatArray(256)
    private var hitYs = FloatArray(256)

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val proj = mapView.projection ?: return
        val snap = holder.snapshot
        val density = mapView.resources.displayMetrics.density
        val isDark = snap.isDark
        val cw = canvas.width.toFloat()
        val ch = canvas.height.toFloat()

        scratchGeo.setCoords(snap.centerMapLat, snap.centerMapLon)
        proj.toPixels(scratchGeo, centerPt)

        // 1. Concentric range rings
        if (snap.ringEdges.isNotEmpty()) {
            ringPaint.color = if (isDark) Color.argb(46, 255, 255, 255) else Color.argb(42, 0, 0, 0)
            ringPaint.strokeWidth = 1f * density
            textPaint.textSize = 10f * density
            textPaint.color = if (isDark) Color.argb(120, 255, 255, 255) else Color.argb(120, 0, 0, 0)

            for (i in snap.ringEdges.indices) {
                val (km, eLat, eLon) = snap.ringEdges[i]
                scratchGeo.setCoords(eLat, eLon)
                proj.toPixels(scratchGeo, scratchPt)
                val radiusPx = hypot((scratchPt.x - centerPt.x).toDouble(), (scratchPt.y - centerPt.y).toDouble()).toFloat()
                if (radiusPx > 16f && radiusPx < max(cw, ch) * 1.5f) {
                    canvas.drawCircle(centerPt.x.toFloat(), centerPt.y.toFloat(), radiusPx, ringPaint)
                    canvas.drawText("${km}km", centerPt.x + 4f * density, centerPt.y - radiusPx + 12f * density, textPaint)
                }
            }
        }

        // 2. Airport marker & extended runway approach lines
        scratchGeo.setCoords(snap.airportMapLat, snap.airportMapLon)
        proj.toPixels(scratchGeo, apPt)
        if (snap.runwayEnds.isNotEmpty()) {
            runwayPaint.color = if (isDark) Color.argb(130, 10, 132, 255) else Color.argb(135, 0, 122, 255)
            runwayPaint.strokeWidth = 1.4f * density
            for (i in snap.runwayEnds.indices) {
                val (endLat, endLon) = snap.runwayEnds[i]
                scratchGeo.setCoords(endLat, endLon)
                proj.toPixels(scratchGeo, scratchPt)
                canvas.drawLine(apPt.x.toFloat(), apPt.y.toFloat(), scratchPt.x.toFloat(), scratchPt.y.toFloat(), runwayPaint)
            }
        }
        iconFillPaint.color = if (isDark) Color.WHITE else Color.BLACK
        canvas.drawCircle(apPt.x.toFloat(), apPt.y.toFloat(), 4f * density, iconFillPaint)
        textPaint.textSize = 11f * density
        textPaint.color = if (isDark) Color.WHITE else Color.BLACK
        canvas.drawText(snap.airportIata, apPt.x + 7f * density, apPt.y + 4f * density, textPaint)

        // 3. Flight trails (reusing a single Path object)
        if (snap.trails.isNotEmpty()) {
            trailPaint.strokeWidth = 1.7f * density
            for (i in snap.trails.indices) {
                val trail = snap.trails[i]
                val coords = trail.mapCoords
                val baseColor = trail.tier.colorInt(isDark)
                trailPaint.color = Color.argb(
                    if (trail.isSelected) 220 else if (trail.tier == RarityTier.COMMON) 75 else 145,
                    Color.red(baseColor),
                    Color.green(baseColor),
                    Color.blue(baseColor)
                )
                scratchTrailPath.rewind()
                var idx = 0
                while (idx < coords.size) {
                    scratchGeo.setCoords(coords[idx].toDouble(), coords[idx + 1].toDouble())
                    proj.toPixels(scratchGeo, scratchPt)
                    if (idx == 0) scratchTrailPath.moveTo(scratchPt.x.toFloat(), scratchPt.y.toFloat())
                    else scratchTrailPath.lineTo(scratchPt.x.toFloat(), scratchPt.y.toFloat())
                    idx += 2
                }
                canvas.drawPath(scratchTrailPath, trailPaint)
            }
        }

        // 4. Dashed tracking line for selected aircraft
        val sel = snap.selected
        if (sel != null) {
            scratchGeo.setCoords(sel.mapLat, sel.mapLon)
            proj.toPixels(scratchGeo, scratchPt)
            val c = sel.tier.colorInt(isDark)
            trackLinePaint.color = Color.argb(180, Color.red(c), Color.green(c), Color.blue(c))
            trackLinePaint.strokeWidth = 1.8f * density
            canvas.drawLine(scratchPt.x.toFloat(), scratchPt.y.toFloat(), apPt.x.toFloat(), apPt.y.toFloat(), trackLinePaint)
        }

        // 5. Aircraft icons (pre-sorted, zero allocations)
        hitHexes.clear()
        val list = snap.aircraft
        if (hitXs.size < list.size) {
            hitXs = FloatArray(list.size + 64)
            hitYs = FloatArray(list.size + 64)
        }

        textPaint.textSize = 10f * density
        val padX = 5f * density
        val padY = 3f * density

        for (i in list.indices) {
            val ac = list[i]
            scratchGeo.setCoords(ac.mapLat, ac.mapLon)
            proj.toPixels(scratchGeo, scratchPt)
            val x = scratchPt.x.toFloat()
            val y = scratchPt.y.toFloat()
            if (x < -80f || x > cw + 80f || y < -80f || y > ch + 80f) continue

            val hitIdx = hitHexes.size
            hitHexes.add(ac.hex)
            hitXs[hitIdx] = x
            hitYs[hitIdx] = y

            val color = ac.tier.colorInt(isDark)
            val scale = when {
                ac.isSelected -> 1.30f
                ac.tier == RarityTier.MYTHIC -> 1.24f
                ac.tier == RarityTier.LEGENDARY -> 1.16f
                ac.tier == RarityTier.EPIC -> 1.07f
                ac.tier == RarityTier.RARE -> 0.98f
                else -> 0.78f
            } * density

            // Prominent halo for mythic (red), legendary (gold), selected, or rare ground aircraft at the airport
            if (ac.isSelected || ac.tier.rank >= RarityTier.LEGENDARY.rank || (ac.onGround && ac.tier.rank >= RarityTier.RARE.rank)) {
                val isMythic = ac.tier == RarityTier.MYTHIC
                val haloRadius = when {
                    ac.onGround -> 14f * density
                    isMythic -> 19f * density
                    else -> 17f * density
                }
                iconFillPaint.color = Color.argb(
                    if (ac.isSelected) 58 else if (isMythic) 52 else if (ac.onGround) 42 else 36,
                    Color.red(color), Color.green(color), Color.blue(color)
                )
                canvas.drawCircle(x, y, haloRadius, iconFillPaint)
                if (ac.isSelected || ac.onGround || isMythic) {
                    iconStrokePaint.color = color
                    iconStrokePaint.strokeWidth = (if (ac.isSelected || isMythic) 1.6f else 1.1f) * density
                    canvas.drawCircle(x, y, haloRadius, iconStrokePaint)
                }
            }

            // Draw rotated pre-built aircraft silhouette
            val unitPath = when (ac.silhouette) {
                AircraftSilhouette.QUAD_OR_WIDE, AircraftSilhouette.CARGO -> widePath
                AircraftSilhouette.BIZJET -> bizjetPath
                AircraftSilhouette.NARROW -> narrowPath
            }
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(ac.trackDeg)
            canvas.scale(scale, scale)
            iconFillPaint.color = color
            canvas.drawPath(unitPath, iconFillPaint)
            iconStrokePaint.color = if (isDark) Color.argb(180, 0, 0, 0) else Color.argb(140, 255, 255, 255)
            iconStrokePaint.strokeWidth = 0.9f / (scale / density)
            canvas.drawPath(unitPath, iconStrokePaint)
            canvas.restore()

            // Crisp pill label
            val label = ac.label
            if (label != null) {
                val tw = textPaint.measureText(label)
                scratchRect.set(
                    x + 12f * density,
                    y - 9f * density - padY,
                    x + 12f * density + tw + padX * 2f,
                    y + 4f * density + padY
                )
                chipBgPaint.color = if (isDark) Color.argb(210, 20, 20, 22) else Color.argb(230, 255, 255, 255)
                canvas.drawRoundRect(scratchRect, 5f * density, 5f * density, chipBgPaint)
                textPaint.color = if (ac.tier.rank >= RarityTier.EPIC.rank) color else if (isDark) Color.WHITE else Color.BLACK
                canvas.drawText(label, scratchRect.left + padX, y + 2f * density, textPaint)
            }
        }
    }

    private fun buildBaseAircraftPath(silhouette: AircraftSilhouette): Path {
        val p = Path()
        when (silhouette) {
            AircraftSilhouette.QUAD_OR_WIDE, AircraftSilhouette.CARGO -> {
                p.moveTo(0f, -13f)
                p.lineTo(1.8f, -6f)
                p.lineTo(12.5f, 0.5f)
                p.lineTo(12.5f, 3.0f)
                p.lineTo(2.0f, 0.5f)
                p.lineTo(1.6f, 8.2f)
                p.lineTo(5.2f, 10.6f)
                p.lineTo(5.2f, 12.4f)
                p.lineTo(0f, 11.0f)
                p.lineTo(-5.2f, 12.4f)
                p.lineTo(-5.2f, 10.6f)
                p.lineTo(-1.6f, 8.2f)
                p.lineTo(-2.0f, 0.5f)
                p.lineTo(-12.5f, 3.0f)
                p.lineTo(-12.5f, 0.5f)
                p.lineTo(-1.8f, -6f)
                p.close()
            }
            AircraftSilhouette.BIZJET -> {
                p.moveTo(0f, -11.5f)
                p.lineTo(1.2f, -4.5f)
                p.lineTo(9.5f, 2.0f)
                p.lineTo(9.5f, 3.6f)
                p.lineTo(1.3f, 1.5f)
                p.lineTo(1.1f, 7.6f)
                p.lineTo(4.5f, 9.8f)
                p.lineTo(4.5f, 11.0f)
                p.lineTo(0f, 9.8f)
                p.lineTo(-4.5f, 11.0f)
                p.lineTo(-4.5f, 9.8f)
                p.lineTo(-1.1f, 7.6f)
                p.lineTo(-1.3f, 1.5f)
                p.lineTo(-9.5f, 3.6f)
                p.lineTo(-9.5f, 2.0f)
                p.lineTo(-1.2f, -4.5f)
                p.close()
            }
            AircraftSilhouette.NARROW -> {
                p.moveTo(0f, -11f)
                p.lineTo(1.4f, -4.5f)
                p.lineTo(10f, 0.8f)
                p.lineTo(10f, 2.7f)
                p.lineTo(1.5f, 0.7f)
                p.lineTo(1.2f, 7.2f)
                p.lineTo(4.2f, 9.3f)
                p.lineTo(4.2f, 10.8f)
                p.lineTo(0f, 9.6f)
                p.lineTo(-4.2f, 10.8f)
                p.lineTo(-4.2f, 9.3f)
                p.lineTo(-1.2f, 7.2f)
                p.lineTo(-1.5f, 0.7f)
                p.lineTo(-10f, 2.7f)
                p.lineTo(-10f, 0.8f)
                p.lineTo(-1.4f, -4.5f)
                p.close()
            }
        }
        return p
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        val density = mapView.resources.displayMetrics.density
        val hitRadius = 30f * density
        var closestHex: String? = null
        var bestDist = hitRadius

        for (i in hitHexes.size - 1 downTo 0) {
            val d = hypot((e.x - hitXs[i]).toDouble(), (e.y - hitYs[i]).toDouble()).toFloat()
            if (d < bestDist) {
                bestDist = d
                closestHex = hitHexes[i]
            }
        }
        holder.onSelectAircraft(closestHex)
        return closestHex != null
    }
}
