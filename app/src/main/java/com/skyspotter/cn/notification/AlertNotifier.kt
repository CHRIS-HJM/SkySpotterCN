package com.skyspotter.cn.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import com.skyspotter.cn.MainActivity
import com.skyspotter.cn.R
import com.skyspotter.cn.data.CoordTransform
import com.skyspotter.cn.data.RadarUiState
import com.skyspotter.cn.model.*
import kotlin.math.abs

class AlertNotifier(
    private val context: Context,
    val soundManager: SoundManager
) {
    companion object {
        const val CHANNEL_LOCKSCREEN = "skyspotter_lockscreen_card_v1"
        const val NOTIFICATION_ID_LOCKSCREEN = 1001
        const val EXTRA_FOCUS_HEX = "extra_focus_hex"
        const val EXTRA_OPEN_FORECAST = "extra_open_forecast"
    }

    private val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureLockScreenChannel()
    }

    private fun ensureLockScreenChannel() {
        val existing = nm.getNotificationChannel(CHANNEL_LOCKSCREEN)
        if (existing == null) {
            val ch = NotificationChannel(
                CHANNEL_LOCKSCREEN,
                "锁屏实时状态卡片",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "在锁屏和通知栏实时展示关注的稀有飞机进度、距离与预计落地时间"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun ensureAlertChannel(tier: RarityTier, soundSpec: String): String {
        val hash = abs(soundSpec.hashCode()).toString(36)
        val prefix = "skyspotter_alert_${tier.name.lowercase()}_"
        val channelId = "$prefix$hash"

        // Clean up older channels for this tier if user changed the sound
        nm.notificationChannels
            .filter { it.id.startsWith(prefix) && it.id != channelId }
            .forEach { nm.deleteNotificationChannel(it.id) }

        if (nm.getNotificationChannel(channelId) == null) {
            val soundUri = soundManager.resolveUri(soundSpec)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val ch = NotificationChannel(
                channelId,
                "${tier.label}飞机提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "发现${tier.label}级稀有飞机过境或即将降落时弹出消息提醒"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                vibrationPattern = when (tier) {
                    RarityTier.MYTHIC -> longArrayOf(0, 220, 90, 220, 90, 320)
                    RarityTier.LEGENDARY -> longArrayOf(0, 180, 100, 180, 100, 260)
                    RarityTier.EPIC -> longArrayOf(0, 160, 100, 160)
                    else -> longArrayOf(0, 140)
                }
                if (soundUri != null) {
                    setSound(soundUri, audioAttrs)
                } else {
                    setSound(null, null)
                }
            }
            nm.createNotificationChannel(ch)
        }
        return channelId
    }

    fun buildLockScreenNotification(
        state: RadarUiState,
        settings: AppSettings,
        airport: Airport
    ): Notification {
        ensureLockScreenChannel()
        val tracked = state.lockScreenAircraft
        val rareArrivalsCount = state.aircraft.count {
            it.isApproachingFocus && it.rarity.tier.rank >= RarityTier.RARE.rank
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            tracked?.let { putExtra(EXTRA_FOCUS_HEX, it.hex) }
        }
        val openPending = PendingIntent.getActivity(
            context,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = Intent(context, RadarMonitorService::class.java).apply {
            action = RadarMonitorService.ACTION_CYCLE_NEXT
        }
        val nextPending = PendingIntent.getService(
            context,
            101,
            nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, RadarMonitorService::class.java).apply {
            action = RadarMonitorService.ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            context,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_LOCKSCREEN)
            .setSmallIcon(R.drawable.ic_notif_plane)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openPending)
            .addAction(0, "切换下一架", nextPending)
            .addAction(0, "停止后台", stopPending)

        if (tracked != null) {
            val tierBadge = when (tracked.rarity.tier) {
                RarityTier.MYTHIC -> "红 · 世界瞩目"
                RarityTier.LEGENDARY -> "金 · 超级稀有"
                RarityTier.EPIC -> "紫 · 稀有"
                RarityTier.RARE -> "蓝 · 少见"
                RarityTier.COMMON -> "常见"
            }
            val dir = CoordTransform.compassDirectionCn(tracked.bearingFromFocusDeg)
            val etaPart = when {
                tracked.isAtFocusAirport -> "${airport.nameCn} · ${tracked.status.label}"
                tracked.etaMinutesToFocus != null -> "预计 ${tracked.etaMinutesToFocus} 分钟落地${airport.nameCn}"
                else -> "${tracked.status.label} · 距${airport.nameCn} ${tracked.distanceToFocusKm.toInt()}km"
            }
            val airlineTag = buildString {
                if (tracked.airlineName.isNotBlank()) append(tracked.airlineName)
                if (isNotEmpty()) append("·")
                append(tracked.role.shortLabel)
            }
            val title = "[$tierBadge] ${tracked.displayTitle}"
            val shortBody = if (tracked.onGround) {
                "$airlineTag · $etaPart · ${tracked.routeText}"
            } else {
                "$airlineTag · $etaPart · $dir"
            }
            val expandedBody = buildString {
                append("$airlineTag · $etaPart")
                append("\n")
                if (tracked.onGround) {
                    append("状态：${tracked.status.label} · 地面速度 ${tracked.groundSpeedKmh}km/h")
                } else {
                    append("当前位置：${airport.nameCn}${dir} ${tracked.distanceToFocusKm.toInt()}km")
                    append(" · 高度 ${tracked.altitudeMeters}m · 地速 ${tracked.groundSpeedKmh}km/h")
                }
                if (tracked.registration.isNotBlank() || tracked.callsign.isNotBlank()) {
                    append("\n")
                    append("注册号 ${tracked.registration.ifBlank { "-" }} · 航班 ${tracked.callsign} · ${tracked.routeText}")
                }
            }

            builder
                .setColor(tracked.rarity.tier.darkArgb)
                .setContentTitle(title)
                .setContentText(shortBody)
                .setSubText("${airport.nameCn} · 进港稀有 $rareArrivalsCount 架")
                .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))

            tracked.progressPercent?.let { prog ->
                builder.setProgress(100, prog, false)
            }
        } else {
            val focusName = if (settings.focusMode == RadarFocusMode.NEARBY) "我的附近" else airport.nameCn
            builder
                .setColor(0xFF0A84FF.toInt())
                .setContentTitle("天际雷达值守中 · $focusName")
                .setContentText("当前监控 ${state.aircraft.size} 架民航 · 暂无达到提醒级别的稀有飞机")
                .setSubText(state.dataSourceLabel)
        }

        return builder.build()
    }

    fun updateLockScreenCard(
        state: RadarUiState,
        settings: AppSettings,
        airport: Airport
    ) {
        if (!settings.backgroundLockScreenCard) return
        runCatching {
            val notif = buildLockScreenNotification(state, settings, airport)
            nm.notify(NOTIFICATION_ID_LOCKSCREEN, notif)
        }
    }

    fun sendRarityAlert(
        aircraft: Aircraft,
        settings: AppSettings,
        airport: Airport,
        arrivingSoon: Boolean
    ) {
        val soundSpec = when (aircraft.rarity.tier) {
            RarityTier.MYTHIC -> settings.mythicSoundUri
            RarityTier.LEGENDARY -> settings.legendarySoundUri
            RarityTier.EPIC -> settings.epicSoundUri
            else -> settings.rareSoundUri
        }
        val channelId = ensureAlertChannel(aircraft.rarity.tier, soundSpec)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FOCUS_HEX, aircraft.hex)
        }
        val pending = PendingIntent.getActivity(
            context,
            aircraft.hex.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dir = CoordTransform.compassDirectionCn(aircraft.bearingFromFocusDeg)
        val airlinePrefix = if (aircraft.airlineName.isNotBlank()) "${aircraft.airlineName}（${aircraft.role.shortLabel}）· " else ""
        val title = "[${aircraft.rarity.tier.label}] ${aircraft.displayTitle}"
        val summary = if (arrivingSoon && aircraft.etaMinutesToFocus != null) {
            "${airlinePrefix}预计 ${aircraft.etaMinutesToFocus} 分钟后降落${airport.nameCn} · 当前位于${dir} ${aircraft.distanceToFocusKm.toInt()}km · 高度 ${aircraft.altitudeMeters}m"
        } else {
            "${airlinePrefix}正在附近${dir} ${aircraft.distanceToFocusKm.toInt()}km 飞过 · 高度 ${aircraft.altitudeMeters}m · ${aircraft.routeText}"
        }

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_plane)
            .setColor(aircraft.rarity.tier.darkArgb)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            nm.notify(2000 + abs(aircraft.hex.hashCode() % 8000), notif)
        }
    }

    fun sendTestAlert(tier: RarityTier, settings: AppSettings, airport: Airport) {
        val sample = Aircraft(
            hex = "test_${tier.name.lowercase()}",
            callsign = if (tier == RarityTier.MYTHIC) "ADB392F" else "CES9191",
            registration = when (tier) {
                RarityTier.MYTHIC -> "UR-82008"
                RarityTier.LEGENDARY -> "B-2485"
                RarityTier.EPIC -> "B-2002"
                else -> "B-1115"
            },
            typeCode = when (tier) {
                RarityTier.MYTHIC -> "A124"
                RarityTier.LEGENDARY -> "B748"
                RarityTier.EPIC -> "B77W"
                else -> "B789"
            },
            typeDescription = "测试机型",
            airlineName = when (tier) {
                RarityTier.MYTHIC -> "安东诺夫航空"
                RarityTier.LEGENDARY -> "中国国际航空"
                RarityTier.EPIC -> "中国东方航空"
                else -> "吉祥航空"
            },
            role = if (tier == RarityTier.MYTHIC) AircraftRole.CARGO else AircraftRole.PASSENGER,
            lat = airport.lat + 0.4,
            lon = airport.lon + 0.5,
            altitudeFeet = 14800,
            groundSpeedKnots = 355.0,
            trackDegrees = 225.0,
            verticalRateFpm = -1100,
            originIata = "PEK",
            destIata = airport.iata,
            rarity = RarityAssessment(
                tier = tier,
                tagTitle = when (tier) {
                    RarityTier.MYTHIC -> "安-124（世界瞩目测试）"
                    RarityTier.LEGENDARY -> "国航 波音 747-8（测试）"
                    RarityTier.EPIC -> "东航 进博号 · B777-300ER（测试）"
                    else -> "波音 787-9（测试）"
                },
                reason = "音效与锁屏提醒测试"
            ),
            silhouette = AircraftSilhouette.QUAD_OR_WIDE,
            distanceToFocusKm = 86.0,
            bearingFromFocusDeg = 50.0,
            isApproachingFocus = true,
            etaMinutesToFocus = 15,
            progressPercent = 74
        )
        sendRarityAlert(sample, settings, airport, arrivingSoon = true)
    }

    fun sendForecastAdvanceAlert(
        item: RareForecastItem,
        settings: AppSettings
    ) {
        val soundSpec = when (item.rarityTier) {
            RarityTier.MYTHIC -> settings.mythicSoundUri
            RarityTier.LEGENDARY -> settings.legendarySoundUri
            RarityTier.EPIC -> settings.epicSoundUri
            else -> settings.rareSoundUri
        }
        val channelId = ensureAlertChannel(item.rarityTier, soundSpec)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FORECAST, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            3000 + abs(item.id.hashCode() % 4000),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val airportTag = item.airportIata?.let { "${item.airportNameCn} $it" } ?: item.airportNameCn
        val title = "${item.plannedDateLabel}计划降落 · $airportTag"
        val body = "[${item.rarityTier.label}] ${item.aircraftTitle}\n${item.conciseSummary}（来源：${item.sourceName}）"

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_plane)
            .setColor(item.rarityTier.darkArgb)
            .setContentTitle(title)
            .setContentText("[${item.rarityTier.label}] ${item.aircraftTitle} · ${item.conciseSummary}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            nm.notify(12000 + abs(item.id.hashCode() % 8000), notif)
        }
    }

    fun sendTestForecastAlert(settings: AppSettings) {
        val airport = AirportCatalog.byIata(
            settings.favoriteAirports.firstOrNull() ?: settings.selectedAirportIata
        )
        val sample = RareForecastItem(
            id = "test_forecast_${System.currentTimeMillis()}",
            airportIata = airport.iata,
            airportNameCn = airport.nameCn,
            aircraftTypeCode = "A388",
            aircraftTitle = "空客 A380-800（预告测试）",
            registration = "A6-EUX",
            rarityTier = RarityTier.LEGENDARY,
            plannedDateLabel = "2天后",
            daysUntilArrival = 2,
            conciseSummary = "已关注机场提前提醒测试：预计 2 天后有稀有四发宽体机计划降落${airport.nameCn}",
            sourceName = "提前预告",
            matchesFollowedAirport = true,
            matchesWatchedAircraft = true,
            isSimulated = true
        )
        sendForecastAdvanceAlert(sample, settings)
    }
}
