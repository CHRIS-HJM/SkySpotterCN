package com.skyspotter.cn.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object AircraftPhotoLoader {

    private const val USER_AGENT =
        "SkySpotterCN/1.1 (Android aviation spotter app; contact 1950172140@qq.com)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    // In-memory decoded bitmap cache (~16 MB cap)
    private val memoryCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    // Track failed lookups temporarily so we don't hammer unreachable endpoints
    private val failedUntilMs = ConcurrentHashMap<String, Long>()

    private val wikiPageByType: Map<String, String> = mapOf(
        "A388" to "Airbus_A380",
        "A380" to "Airbus_A380",
        "B748" to "Boeing_747-8",
        "B744" to "Boeing_747-400",
        "B742" to "Boeing_747",
        "B74S" to "Boeing_747SP",
        "B747" to "Boeing_747",
        "C919" to "Comac_C919",
        "C909" to "Comac_C909",
        "ARJ21" to "Comac_C909",
        "AJ27" to "Comac_C909",
        "A124" to "Antonov_An-124_Ruslan",
        "AN124" to "Antonov_An-124_Ruslan",
        "A3ST" to "Airbus_Beluga",
        "A337" to "Airbus_BelugaXL",
        "BLCF" to "Boeing_Dreamlifter",
        "MD11" to "McDonnell_Douglas_MD-11",
        "DC10" to "McDonnell_Douglas_DC-10",
        "IL76" to "Ilyushin_Il-76",
        "IL96" to "Ilyushin_Il-96",
        "T204" to "Tupolev_Tu-204",
        "A35K" to "Airbus_A350",
        "A359" to "Airbus_A350",
        "A350" to "Airbus_A350",
        "A346" to "Airbus_A340",
        "A345" to "Airbus_A340",
        "A343" to "Airbus_A340",
        "A340" to "Airbus_A340",
        "A339" to "Airbus_A330neo",
        "A338" to "Airbus_A330neo",
        "A333" to "Airbus_A330",
        "A332" to "Airbus_A330",
        "A330" to "Airbus_A330",
        "A306" to "Airbus_A300",
        "B77W" to "Boeing_777",
        "B77L" to "Boeing_777",
        "B77F" to "Boeing_777",
        "B772" to "Boeing_777",
        "B778" to "Boeing_777X",
        "B779" to "Boeing_777X",
        "B777" to "Boeing_777",
        "B78X" to "Boeing_787_Dreamliner",
        "B789" to "Boeing_787_Dreamliner",
        "B788" to "Boeing_787_Dreamliner",
        "B787" to "Boeing_787_Dreamliner",
        "B763" to "Boeing_767",
        "B764" to "Boeing_767",
        "B752" to "Boeing_757",
        "B753" to "Boeing_757",
        "GLF6" to "Gulfstream_G650",
        "GA7C" to "Gulfstream_G700",
        "GA6C" to "Gulfstream_G500/G600",
        "GA5C" to "Gulfstream_G500/G600",
        "GL7T" to "Bombardier_Global_7500",
        "GLEX" to "Bombardier_Global_Express",
        "FA8X" to "Dassault_Falcon_8X",
        "FA7X" to "Dassault_Falcon_7X",
        "A21N" to "Airbus_A321neo",
        "A20N" to "Airbus_A320neo_family",
        "A321" to "Airbus_A321",
        "A320" to "Airbus_A320_family",
        "A319" to "Airbus_A319",
        "B39M" to "Boeing_737_MAX",
        "B38M" to "Boeing_737_MAX",
        "B738" to "Boeing_737_Next_Generation",
        "B737" to "Boeing_737"
    )

    fun resolveWikiPage(typeCode: String): String? {
        val tc = typeCode.trim().uppercase()
        if (tc.isEmpty()) return null
        wikiPageByType[tc]?.let { return it }
        return when {
            tc.startsWith("A38") -> "Airbus_A380"
            tc.startsWith("B74") -> "Boeing_747"
            tc.startsWith("A35") -> "Airbus_A350"
            tc.startsWith("A34") -> "Airbus_A340"
            tc.startsWith("A33") -> "Airbus_A330"
            tc.startsWith("B78") -> "Boeing_787_Dreamliner"
            tc.startsWith("B77") -> "Boeing_777"
            tc.startsWith("B76") -> "Boeing_767"
            tc.startsWith("B75") -> "Boeing_757"
            tc.startsWith("B73") || tc.startsWith("B38") || tc.startsWith("B39") -> "Boeing_737"
            tc.startsWith("A32") || tc.startsWith("A31") || tc.startsWith("A20") || tc.startsWith("A21") -> "Airbus_A320_family"
            tc.startsWith("C91") -> "Comac_C919"
            tc.startsWith("C90") || tc.startsWith("ARJ") -> "Comac_C909"
            else -> null
        }
    }

    suspend fun loadPhoto(context: Context, typeCode: String): Bitmap? {
        val wikiPage = resolveWikiPage(typeCode) ?: return null
        val cacheKey = wikiPage.replace('/', '_')

        memoryCache.get(cacheKey)?.let { return it }

        val now = System.currentTimeMillis()
        val retryAfter = failedUntilMs[cacheKey] ?: 0L
        if (now < retryAfter) return null

        return withContext(Dispatchers.IO) {
            // 1. Check disk cache
            val cacheDir = File(context.cacheDir, "aircraft_photos").apply { mkdirs() }
            val diskFile = File(cacheDir, "$cacheKey.jpg")
            if (diskFile.exists() && diskFile.length() > 1024L) {
                val bmp = BitmapFactory.decodeFile(diskFile.absolutePath)
                if (bmp != null) {
                    memoryCache.put(cacheKey, bmp)
                    return@withContext bmp
                }
            }

            // 2. Fetch summary JSON from Wikipedia REST API to get real aircraft thumbnail URL
            try {
                val summaryReq = Request.Builder()
                    .url("https://en.wikipedia.org/api/rest_v1/page/summary/$wikiPage")
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()

                val thumbUrl = client.newCall(summaryReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string() ?: return@use null
                    val json = JSONObject(body)
                    json.optJSONObject("thumbnail")?.optString("source")
                        ?.takeIf { it.startsWith("http") }
                }

                if (thumbUrl.isNullOrBlank()) {
                    failedUntilMs[cacheKey] = System.currentTimeMillis() + 10 * 60 * 1000L
                    return@withContext null
                }

                val imgReq = Request.Builder()
                    .url(thumbUrl)
                    .header("User-Agent", USER_AGENT)
                    .build()

                val bytes = client.newCall(imgReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body?.bytes()
                }

                if (bytes == null || bytes.size < 1024) {
                    failedUntilMs[cacheKey] = System.currentTimeMillis() + 10 * 60 * 1000L
                    return@withContext null
                }

                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    runCatching {
                        FileOutputStream(diskFile).use { it.write(bytes) }
                    }
                    memoryCache.put(cacheKey, bmp)
                    return@withContext bmp
                }
            } catch (_: Exception) {
                failedUntilMs[cacheKey] = System.currentTimeMillis() + 5 * 60 * 1000L
            }
            null
        }
    }
}
