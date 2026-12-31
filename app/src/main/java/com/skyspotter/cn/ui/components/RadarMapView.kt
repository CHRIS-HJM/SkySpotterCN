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
    overlayState.isDark = isDark
    overlayState.settings = settings
    overlayState.focusAirport = focusAirport
    overlayState.userLat = userLat
    overlayState.userLon = userLon
    overlayState.aircraft = aircraft
    overlayState.trails = trails
    overlayState.selectedHex = selectedHex
    overlayState.onSelectAircraft = onSelectAircraft

    val lastAppliedTileKey = remember { mutableStateOf("") }
    val lastCameraId = remember { mutableStateOf(-1L) }

    val useGcj = when (settings.mapSource) {
        MapSourceType.AMAP_STD, MapSourceType.AMAP_SAT -> true
        MapSourceType.CUSTOM_XYZ -> settings.customTileUsesGcj02
        else -> false
    }
    overlayState.useGcj02 = useGcj

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                minZoomLevel = 4.5
                maxZoomLevel = 16.5
                isTilesScaledToDpi = true
                val (initLat, initLon) = toMapCoord(focusAirport.lat, focusAirport.lon, useGcj)
                controller.setZoom(9.2)
                controller.setCenter(GeoPoint(initLat, initLon))
                overlays.add(RadarCanvasOverlay(overlayState))
            }
        },
        update = { mapView ->
            // 1. Update tile source and OLED dark filter when theme or source changes
            val tileKey = "${settings.mapSource.name}|$isDark|${settings.customTileUrl}"
            if (lastAppliedTileKey.value != tileKey) {
                lastAppliedTileKey.value = tileKey
                mapView.setTileSource(createTileSource(settings, isDark))
                mapView.setBackgroundColor(if (isDark) Color.BLACK else Color.parseColor("#F2F2F7"))
                mapView.overlayManager.tilesOverlay.loadingBackgroundColor =
                    if (isDark) Color.BLACK else Color.parseColor("#F2F2F7")
                mapView.overlayManager.tilesOverlay.loadingLineColor =
                    if (isDark) Color.parseColor("#1C1C1E") else Color.parseColor("#E5E5EA")

                // Apply sleek dark radar filter when using light-only maps (AMap Std / OSM) in True Black mode
                if (isDark && (settings.mapSource == MapSourceType.AMAP_STD || settings.mapSource == MapSourceType.OSM)) {
                    val matrix = ColorMatrix(
                        floatArrayOf(
                            -0.88f, 0f, 0f, 0f, 235f,
                            0f, -0.88f, 0f, 0f, 235f,
                            0f, 0f, -0.88f, 0f, 240f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    mapView.overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(matrix))
                } else {
                    mapView.overlayManager.tilesOverlay.setColorFilter(null)
                }
            }

            // 2. Apply explicit camera jump command (center on airport / user / selected aircraft)
            if (cameraCommand != null && cameraCommand.id != lastCameraId.value) {
                lastCameraId.value = cameraCommand.id
                val (cLat, cLon) = toMapCoord(cameraCommand.lat, cameraCommand.lon, useGcj)
                val target = GeoPoint(cLat, cLon)
                cameraCommand.zoom?.let { mapView.controller.animateTo(target, it, 550L) }
                    ?: mapView.controller.animateTo(target)
            }

            mapView.invalidate()
        }
    )
}

private fun toMapCoord(lat: Double, lon: Double, useGcj: Boolean): Pair<Double, Double> {
    return if (useGcj) CoordTransform.wgs84ToGcj02(lat, lon) else lat to lon
}

private fun createTileSource(settings: AppSettings, isDark: Boolean): OnlineTileSourceBase {
    return when (settings.mapSource) {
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
                createTileSource(settings.copy(mapSource = MapSourceType.MINIMAL), isDark)
            }
        }
    }
}

private class RadarOverlayHolder {
    var isDark: Boolean = true
    var useGcj02: Boolean = false
    var settings: AppSettings = AppSettings()
    var focusAirport: Airport = AirportCatalog.all.first()
    var userLat: Double? = null
    var userLon: Double? = null
    var aircraft: List<Aircraft> = emptyList()
    var trails: Map<String, List<TrailPoint>> = emptyMap()
    var selectedHex: String? = null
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

    private val screenHitPoints = mutableListOf<Triple<String, Float, Float>>()

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val proj = mapView.projection ?: return
        val density = mapView.resources.displayMetrics.density
        val isDark = holder.isDark
        val settings = holder.settings
        val airport = holder.focusAirport
        val useGcj = holder.useGcj02

        val centerLat = if (settings.focusMode == RadarFocusMode.NEARBY && holder.userLat != null) {
            holder.userLat!!
        } else airport.lat
        val centerLon = if (settings.focusMode == RadarFocusMode.NEARBY && holder.userLon != null) {
            holder.userLon!!
        } else airport.lon

        val (cLat, cLon) = toMapCoord(centerLat, centerLon, useGcj)
        val centerPt = proj.toPixels(GeoPoint(cLat, cLon), null)

        // 1. Subtle concentric range rings
        if (settings.showRangeRings) {
            ringPaint.color = if (isDark) Color.argb(46, 255, 255, 255) else Color.argb(42, 0, 0, 0)
            ringPaint.strokeWidth = 1f * density
            textPaint.textSize = 10f * density
            textPaint.color = if (isDark) Color.argb(120, 255, 255, 255) else Color.argb(120, 0, 0, 0)

            for (km in listOf(15.0, 40.0, 80.0)) {
                val (edgeLat, edgeLon) = CoordTransform.destinationPoint(centerLat, centerLon, 90.0, km)
                val (mEdgeLat, mEdgeLon) = toMapCoord(edgeLat, edgeLon, useGcj)
                val edgePt = proj.toPixels(GeoPoint(mEdgeLat, mEdgeLon), null)
                val radiusPx = hypot((edgePt.x - centerPt.x).toDouble(), (edgePt.y - centerPt.y).toDouble()).toFloat()
                if (radiusPx > 16f && radiusPx < max(canvas.width, canvas.height) * 1.5f) {
                    canvas.drawCircle(centerPt.x.toFloat(), centerPt.y.toFloat(), radiusPx, ringPaint)
                    canvas.drawText("${km.toInt()}km", centerPt.x + 4f * density, centerPt.y - radiusPx + 12f * density, textPaint)
                }
            }
        }

        // 2. Airport marker & final approach extended runway guidelines
        val (apLat, apLon) = toMapCoord(airport.lat, airport.lon, useGcj)
        val apPt = proj.toPixels(GeoPoint(apLat, apLon), null)
        if (settings.showRunwayLines) {
            runwayPaint.color = if (isDark) Color.argb(130, 10, 132, 255) else Color.argb(135, 0, 122, 255)
            runwayPaint.strokeWidth = 1.4f * density
            val hdg1 = airport.primaryRunwayHeading
            val hdg2 = (hdg1 + 180.0) % 360.0
            for (hdg in listOf(hdg1, hdg2)) {
                val (endLat, endLon) = CoordTransform.destinationPoint(airport.lat, airport.lon, hdg, 26.0)
                val (mEndLat, mEndLon) = toMapCoord(endLat, endLon, useGcj)
                val endPt = proj.toPixels(GeoPoint(mEndLat, mEndLon), null)
                canvas.drawLine(apPt.x.toFloat(), apPt.y.toFloat(), endPt.x.toFloat(), endPt.y.toFloat(), runwayPaint)
            }
        }
        // Minimal airport center dot + code
        iconFillPaint.color = if (isDark) Color.WHITE else Color.BLACK
        canvas.drawCircle(apPt.x.toFloat(), apPt.y.toFloat(), 4f * density, iconFillPaint)
        textPaint.textSize = 11f * density
        textPaint.color = if (isDark) Color.WHITE else Color.BLACK
        canvas.drawText(airport.iata, apPt.x + 7f * density, apPt.y + 4f * density, textPaint)

        // 3. Draw flight trails
        if (settings.showFlightTrails) {
            trailPaint.strokeWidth = 1.8f * density
            for (ac in holder.aircraft) {
                val pts = holder.trails[ac.hex] ?: continue
                if (pts.size < 2) continue
                val baseColor = ac.rarity.tier.colorInt(isDark)
                trailPaint.color = Color.argb(
                    if (ac.hex == holder.selectedHex) 220 else if (ac.rarity.tier == RarityTier.COMMON) 80 else 145,
                    Color.red(baseColor),
                    Color.green(baseColor),
                    Color.blue(baseColor)
                )
                val path = Path()
                pts.forEachIndexed { idx, tp ->
                    val (tLat, tLon) = toMapCoord(tp.lat, tp.lon, useGcj)
                    val px = proj.toPixels(GeoPoint(tLat, tLon), null)
                    if (idx == 0) path.moveTo(px.x.toFloat(), px.y.toFloat())
                    else path.lineTo(px.x.toFloat(), px.y.toFloat())
                }
                canvas.drawPath(path, trailPaint)
            }
        }

        // 4. Dashed tracking line for selected aircraft to focus airport
        val selectedAc = holder.aircraft.firstOrNull { it.hex == holder.selectedHex }
        if (selectedAc != null) {
            val (sLat, sLon) = toMapCoord(selectedAc.lat, selectedAc.lon, useGcj)
            val sPt = proj.toPixels(GeoPoint(sLat, sLon), null)
            val c = selectedAc.rarity.tier.colorInt(isDark)
            trackLinePaint.color = Color.argb(180, Color.red(c), Color.green(c), Color.blue(c))
            trackLinePaint.strokeWidth = 1.8f * density
            canvas.drawLine(sPt.x.toFloat(), sPt.y.toFloat(), apPt.x.toFloat(), apPt.y.toFloat(), trackLinePaint)
        }

        // 5. Draw aircraft icons ordered from lowest rarity to highest so Legendary stays on top
        screenHitPoints.clear()
        val ordered = holder.aircraft.sortedBy {
            it.rarity.tier.rank * 10 + (if (it.hex == holder.selectedHex) 100 else 0)
        }

        for (ac in ordered) {
            val (aLat, aLon) = toMapCoord(ac.lat, ac.lon, useGcj)
            val pt = proj.toPixels(GeoPoint(aLat, aLon), null)
            val x = pt.x.toFloat()
            val y = pt.y.toFloat()
            if (x < -80 || x > canvas.width + 80 || y < -80 || y > canvas.height + 80) continue

            screenHitPoints.add(Triple(ac.hex, x, y))

            val isSelected = ac.hex == holder.selectedHex
            val color = ac.rarity.tier.colorInt(isDark)
            val scale = when {
                isSelected -> 1.28f
                ac.rarity.tier == RarityTier.LEGENDARY -> 1.18f
                ac.rarity.tier == RarityTier.EPIC -> 1.08f
                ac.rarity.tier == RarityTier.RARE -> 0.98f
                else -> 0.80f
            } * density

            // Subtle halo for legendary or selected aircraft
            if (isSelected || ac.rarity.tier == RarityTier.LEGENDARY) {
                iconFillPaint.color = Color.argb(if (isSelected) 55 else 38, Color.red(color), Color.green(color), Color.blue(color))
                canvas.drawCircle(x, y, 18f * density, iconFillPaint)
                if (isSelected) {
                    iconStrokePaint.color = color
                    iconStrokePaint.strokeWidth = 1.6f * density
                    canvas.drawCircle(x, y, 18f * density, iconStrokePaint)
                }
            }

            // Draw rotated crisp aircraft vector silhouette
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(ac.trackDegrees.toFloat())
            val planePath = buildAircraftPath(ac.silhouette, scale)
            iconFillPaint.color = color
            canvas.drawPath(planePath, iconFillPaint)
            iconStrokePaint.color = if (isDark) Color.argb(180, 0, 0, 0) else Color.argb(140, 255, 255, 255)
            iconStrokePaint.strokeWidth = 0.9f * density
            canvas.drawPath(planePath, iconStrokePaint)
            canvas.restore()

            // Optional clean compact pill label
            val showLabel = settings.showAircraftLabels &&
                (ac.rarity.tier.rank >= RarityTier.RARE.rank || isSelected)
            if (showLabel) {
                val label = buildString {
                    append(ac.registration.ifBlank { ac.callsign })
                    if (ac.typeCode.isNotBlank()) append(" ${ac.typeCode}")
                    ac.etaMinutesToFocus?.let { append(" · ${it}m") }
                }
                textPaint.textSize = 10f * density
                val tw = textPaint.measureText(label)
                val padX = 5f * density
                val padY = 3f * density
                val rect = RectF(
                    x + 12f * density,
                    y - 9f * density - padY,
                    x + 12f * density + tw + padX * 2,
                    y + 4f * density + padY
                )
                chipBgPaint.color = if (isDark) Color.argb(205, 20, 20, 22) else Color.argb(225, 255, 255, 255)
                canvas.drawRoundRect(rect, 5f * density, 5f * density, chipBgPaint)
                textPaint.color = if (ac.rarity.tier.rank >= RarityTier.EPIC.rank) color else if (isDark) Color.WHITE else Color.BLACK
                canvas.drawText(label, rect.left + padX, y + 2f * density, textPaint)
            }
        }
    }

    private fun buildAircraftPath(silhouette: AircraftSilhouette, s: Float): Path {
        val p = Path()
        when (silhouette) {
            AircraftSilhouette.QUAD_OR_WIDE, AircraftSilhouette.CARGO -> {
                // Widebody / Heavy jet silhouette pointing north (0 deg)
                p.moveTo(0f, -13f * s)
                p.lineTo(1.8f * s, -6f * s)
                p.lineTo(12.5f * s, 0.5f * s)
                p.lineTo(12.5f * s, 3.0f * s)
                p.lineTo(2.0f * s, 0.5f * s)
                p.lineTo(1.6f * s, 8.2f * s)
                p.lineTo(5.2f * s, 10.6f * s)
                p.lineTo(5.2f * s, 12.4f * s)
                p.lineTo(0f, 11.0f * s)
                p.lineTo(-5.2f * s, 12.4f * s)
                p.lineTo(-5.2f * s, 10.6f * s)
                p.lineTo(-1.6f * s, 8.2f * s)
                p.lineTo(-2.0f * s, 0.5f * s)
                p.lineTo(-12.5f * s, 3.0f * s)
                p.lineTo(-12.5f * s, 0.5f * s)
                p.lineTo(-1.8f * s, -6f * s)
                p.close()
            }
            AircraftSilhouette.BIZJET -> {
                // Sleek swept-wing business jet
                p.moveTo(0f, -11.5f * s)
                p.lineTo(1.2f * s, -4.5f * s)
                p.lineTo(9.5f * s, 2.0f * s)
                p.lineTo(9.5f * s, 3.6f * s)
                p.lineTo(1.3f * s, 1.5f * s)
                p.lineTo(1.1f * s, 7.6f * s)
                p.lineTo(4.5f * s, 9.8f * s)
                p.lineTo(4.5f * s, 11.0f * s)
                p.lineTo(0f, 9.8f * s)
                p.lineTo(-4.5f * s, 11.0f * s)
                p.lineTo(-4.5f * s, 9.8f * s)
                p.lineTo(-1.1f * s, 7.6f * s)
                p.lineTo(-1.3f * s, 1.5f * s)
                p.lineTo(-9.5f * s, 3.6f * s)
                p.lineTo(-9.5f * s, 2.0f * s)
                p.lineTo(-1.2f * s, -4.5f * s)
                p.close()
            }
            AircraftSilhouette.NARROW -> {
                p.moveTo(0f, -11f * s)
                p.lineTo(1.4f * s, -4.5f * s)
                p.lineTo(10f * s, 0.8f * s)
                p.lineTo(10f * s, 2.7f * s)
                p.lineTo(1.5f * s, 0.7f * s)
                p.lineTo(1.2f * s, 7.2f * s)
                p.lineTo(4.2f * s, 9.3f * s)
                p.lineTo(4.2f * s, 10.8f * s)
                p.lineTo(0f, 9.6f * s)
                p.lineTo(-4.2f * s, 10.8f * s)
                p.lineTo(-4.2f * s, 9.3f * s)
                p.lineTo(-1.2f * s, 7.2f * s)
                p.lineTo(-1.5f * s, 0.7f * s)
                p.lineTo(-10f * s, 2.7f * s)
                p.lineTo(-10f * s, 0.8f * s)
                p.lineTo(-1.4f * s, -4.5f * s)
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

        // Iterate reversed so higher-rarity planes rendered on top get priority
        for (i in screenHitPoints.indices.reversed()) {
            val (hex, x, y) = screenHitPoints[i]
            val d = hypot((e.x - x).toDouble(), (e.y - y).toDouble()).toFloat()
            if (d < bestDist) {
                bestDist = d
                closestHex = hex
            }
        }
        holder.onSelectAircraft(closestHex)
        return closestHex != null
    }
}
