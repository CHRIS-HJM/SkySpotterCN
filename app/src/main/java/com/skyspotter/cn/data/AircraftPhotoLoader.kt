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
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ExactAircraftPhoto(
    val bitmap: Bitmap,
    val photographer: String? = null,
    val sourceLabel: String = "Planespotters"
)

/**
 * Strict exact-airframe real photo loader.
 *
 * Rules:
 * - ONLY returns a verified photograph of THIS EXACT AIRFRAME (matched by registration, ICAO24 hex,
 *   or Flightradar24 flight ID with registration verification).
 * - NEVER falls back to generic model-only stock images or mismatched airlines.
 * - If no exact-airframe photograph exists, returns null so the UI hides the photo area cleanly.
 */
object AircraftPhotoLoader {

    private const val PLANESPOTTERS_UA =
        "SkySpotterCN/1.3 (+https://github.com/CHRIS-HJM/SkySpotterCN; 1950172140@qq.com)"

    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // In-memory decoded bitmap cache (~24 MB cap)
    private val memoryCache = object : LruCache<String, ExactAircraftPhoto>(24 * 1024) {
        override fun sizeOf(key: String, value: ExactAircraftPhoto): Int =
            (value.bitmap.byteCount / 1024).coerceAtLeast(1)
    }

    // Negative cache so airframes without photos aren't hammered repeatedly (30 min TTL)
    private val notFoundUntilMs = ConcurrentHashMap<String, Long>()
    private val hexRegex = Regex("^[0-9a-f]{6}$")
    private val validRegRegex = Regex("^[A-Z0-9][A-Z0-9-]{2,9}$")

    @Volatile
    private var legacyCacheCleaned = false

    suspend fun loadExactPhoto(
        context: Context,
        registration: String?,
        hex: String? = null,
        fr24Id: String? = null
    ): ExactAircraftPhoto? {
        val cleanReg = registration?.trim()?.uppercase()?.takeIf { validRegRegex.matches(it) }
        val cleanHex = hex?.trim()?.lowercase()?.takeIf { hexRegex.matches(it) }
        val cleanFr24 = fr24Id?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("sim", ignoreCase = true) }

        // Require at least one exact airframe identifier
        if (cleanReg == null && cleanHex == null && cleanFr24 == null) return null

        val cacheKey = cleanReg ?: cleanHex ?: cleanFr24!!

        memoryCache.get(cacheKey)?.let { return it }

        val now = System.currentTimeMillis()
        if (now < (notFoundUntilMs[cacheKey] ?: 0L)) return null

        return withContext(Dispatchers.IO) {
            if (!legacyCacheCleaned) {
                legacyCacheCleaned = true
                runCatching { File(context.cacheDir, "aircraft_photos_v2").deleteRecursively() }
            }

            val cacheDir = File(context.cacheDir, "exact_airframe_photos_v3").apply { mkdirs() }
            val safeFileKey = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val imgFile = File(cacheDir, "$safeFileKey.jpg")
            val metaFile = File(cacheDir, "$safeFileKey.meta")

            // 1. Check disk cache
            if (imgFile.exists() && imgFile.length() > 1500L) {
                val bmp = BitmapFactory.decodeFile(imgFile.absolutePath)
                if (bmp != null && bmp.width >= 100 && bmp.height >= 60) {
                    val meta = runCatching { metaFile.readText() }.getOrNull().orEmpty().split("|")
                    val photo = ExactAircraftPhoto(
                        bitmap = bmp,
                        photographer = meta.getOrNull(0)?.takeIf { it.isNotBlank() },
                        sourceLabel = meta.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Planespotters"
                    )
                    memoryCache.put(cacheKey, photo)
                    return@withContext photo
                }
            }

            // 2. Primary: Planespotters.net Official Public API (by registration, then by hex)
            var foundMeta: Triple<String, String?, String>? = null
            if (cleanReg != null) {
                foundMeta = queryPlanespotters(
                    "https://api.planespotters.net/pub/photos/reg/${URLEncoder.encode(cleanReg, "UTF-8")}"
                )
            }
            if (foundMeta == null && cleanHex != null) {
                foundMeta = queryPlanespotters(
                    "https://api.planespotters.net/pub/photos/hex/$cleanHex"
                )
            }

            // 3. Secondary: Flightradar24 Clickhandler (exact JetPhotos airframe photo, reg-verified)
            if (foundMeta == null && cleanFr24 != null) {
                foundMeta = queryFr24Clickhandler(cleanFr24, cleanReg)
            }

            if (foundMeta == null) {
                notFoundUntilMs[cacheKey] = System.currentTimeMillis() + 30 * 60 * 1000L
                return@withContext null
            }

            val (imageUrl, photographer, sourceLabel) = foundMeta
            val bytes = downloadImageBytes(imageUrl)
            if (bytes != null && bytes.size > 1500) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null && bmp.width >= 100 && bmp.height >= 60) {
                    runCatching {
                        FileOutputStream(imgFile).use { it.write(bytes) }
                        metaFile.writeText("${photographer.orEmpty()}|$sourceLabel")
                    }
                    val result = ExactAircraftPhoto(
                        bitmap = bmp,
                        photographer = photographer,
                        sourceLabel = sourceLabel
                    )
                    memoryCache.put(cacheKey, result)
                    return@withContext result
                }
            }

            notFoundUntilMs[cacheKey] = System.currentTimeMillis() + 10 * 60 * 1000L
            null
        }
    }

    private fun queryPlanespotters(url: String): Triple<String, String?, String>? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", PLANESPOTTERS_UA)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val photos = JSONObject(body).optJSONArray("photos") ?: return null
                if (photos.length() == 0) return null
                val first = photos.optJSONObject(0) ?: return null
                val src = first.optJSONObject("thumbnail_large")?.optString("src")?.takeIf { it.startsWith("http") }
                    ?: first.optJSONObject("thumbnail")?.optString("src")?.takeIf { it.startsWith("http") }
                    ?: return null
                val photographer = first.optString("photographer").trim().takeIf { it.isNotBlank() }
                Triple(src, photographer, "Planespotters")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryFr24Clickhandler(fr24Id: String, expectedReg: String?): Triple<String, String?, String>? {
        return try {
            val url = "https://data-live.flightradar24.com/clickhandler/?version=1.5&flight=${URLEncoder.encode(fr24Id, "UTF-8")}"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val aircraft = JSONObject(body).optJSONObject("aircraft") ?: return null
                val returnedReg = aircraft.optString("registration").trim().uppercase()
                // Strict registration match when both are present
                if (!expectedReg.isNullOrBlank() && returnedReg.isNotBlank() && returnedReg != expectedReg) {
                    return null
                }
                val images = aircraft.optJSONObject("images") ?: return null
                val arr = images.optJSONArray("medium")
                    ?: images.optJSONArray("large")
                    ?: images.optJSONArray("thumbnails")
                    ?: return null
                if (arr.length() == 0) return null
                val first = arr.optJSONObject(0) ?: return null
                val src = first.optString("src").takeIf { it.startsWith("http") } ?: return null
                val photographer = first.optString("copyright").trim().takeIf { it.isNotBlank() }
                Triple(src, photographer, "JetPhotos")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadImageBytes(url: String): ByteArray? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", PLANESPOTTERS_UA)
                .header("Accept", "image/jpeg,image/webp,image/*,*/*")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val ct = resp.header("Content-Type").orEmpty()
                if (!ct.startsWith("image/")) return null
                resp.body?.bytes()
            }
        } catch (_: Exception) {
            null
        }
    }
}
