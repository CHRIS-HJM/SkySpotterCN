package com.skyspotter.cn.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object AircraftPhotoLoader {

    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    // In-memory decoded bitmap cache (~20 MB cap)
    private val memoryCache = object : LruCache<String, Bitmap>(20 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val failedUntilMs = ConcurrentHashMap<String, Long>()

    private val queryByType: Map<String, String> = mapOf(
        "A388" to "Airbus A380-800 aircraft side view",
        "A380" to "Airbus A380-800 aircraft side view",
        "B748" to "Boeing 747-8 aircraft",
        "B744" to "Boeing 747-400 aircraft",
        "B742" to "Boeing 747-200 freighter aircraft",
        "B74S" to "Boeing 747SP aircraft",
        "B747" to "Boeing 747 aircraft",
        "C919" to "COMAC C919 aircraft China Eastern",
        "C909" to "COMAC ARJ21 C909 aircraft",
        "ARJ21" to "COMAC ARJ21 aircraft",
        "AJ27" to "COMAC ARJ21 aircraft",
        "A124" to "Antonov An-124 cargo aircraft",
        "AN124" to "Antonov An-124 cargo aircraft",
        "A3ST" to "Airbus Beluga A300-600ST aircraft",
        "A337" to "Airbus BelugaXL A330-743L aircraft",
        "BLCF" to "Boeing 747 Dreamlifter aircraft",
        "MD11" to "McDonnell Douglas MD-11 aircraft",
        "DC10" to "McDonnell Douglas DC-10 aircraft",
        "IL76" to "Ilyushin Il-76 cargo aircraft",
        "IL96" to "Ilyushin Il-96 aircraft",
        "T204" to "Tupolev Tu-204 aircraft",
        "A35K" to "Airbus A350-1000 aircraft",
        "A359" to "Airbus A350-900 aircraft",
        "A350" to "Airbus A350 aircraft",
        "A346" to "Airbus A340-600 aircraft",
        "A345" to "Airbus A340-500 aircraft",
        "A343" to "Airbus A340-300 aircraft",
        "A340" to "Airbus A340 aircraft",
        "A339" to "Airbus A330-900neo aircraft",
        "A338" to "Airbus A330-800neo aircraft",
        "A333" to "Airbus A330-300 aircraft",
        "A332" to "Airbus A330-200 aircraft",
        "A330" to "Airbus A330 aircraft",
        "A306" to "Airbus A300-600 freighter aircraft",
        "B77W" to "Boeing 777-300ER aircraft",
        "B77L" to "Boeing 777-200LR aircraft",
        "B77F" to "Boeing 777F freighter aircraft",
        "B772" to "Boeing 777-200 aircraft",
        "B773" to "Boeing 777-300 aircraft",
        "B778" to "Boeing 777X aircraft",
        "B779" to "Boeing 777-9 aircraft",
        "B777" to "Boeing 777 aircraft",
        "B78X" to "Boeing 787-10 aircraft",
        "B789" to "Boeing 787-9 aircraft",
        "B788" to "Boeing 787-8 aircraft",
        "B787" to "Boeing 787 aircraft",
        "B763" to "Boeing 767-300 aircraft",
        "B764" to "Boeing 767-400 aircraft",
        "B752" to "Boeing 757-200 aircraft",
        "B753" to "Boeing 757-300 aircraft",
        "GLF6" to "Gulfstream G650 business jet",
        "GA7C" to "Gulfstream G700 business jet",
        "GA6C" to "Gulfstream G600 business jet",
        "GA5C" to "Gulfstream G500 business jet",
        "GL7T" to "Bombardier Global 7500 jet",
        "GLEX" to "Bombardier Global Express jet",
        "FA8X" to "Dassault Falcon 8X jet",
        "FA7X" to "Dassault Falcon 7X jet",
        "A21N" to "Airbus A321neo aircraft",
        "A20N" to "Airbus A320neo aircraft",
        "A321" to "Airbus A321 aircraft",
        "A320" to "Airbus A320 aircraft",
        "A319" to "Airbus A319 aircraft",
        "A19N" to "Airbus A319neo aircraft",
        "B39M" to "Boeing 737 MAX 9 aircraft",
        "B38M" to "Boeing 737 MAX 8 aircraft",
        "B738" to "Boeing 737-800 aircraft",
        "B737" to "Boeing 737-700 aircraft",
        "B739" to "Boeing 737-900 aircraft",
        "E190" to "Embraer E190 aircraft",
        "CRJ9" to "Bombardier CRJ-900 aircraft"
    )

    private fun resolveQuery(typeCode: String): Pair<String, String>? {
        val tc = typeCode.trim().uppercase()
        if (tc.isEmpty()) return null
        queryByType[tc]?.let { return tc to it }
        return when {
            tc.startsWith("A38") -> "A388" to "Airbus A380-800 aircraft side view"
            tc.startsWith("B74") -> "B748" to "Boeing 747-8 aircraft"
            tc.startsWith("A35") -> "A359" to "Airbus A350-900 aircraft"
            tc.startsWith("A34") -> "A346" to "Airbus A340-600 aircraft"
            tc.startsWith("A33") -> "A333" to "Airbus A330-300 aircraft"
            tc.startsWith("B78") -> "B789" to "Boeing 787-9 aircraft"
            tc.startsWith("B77") -> "B77W" to "Boeing 777-300ER aircraft"
            tc.startsWith("B76") -> "B763" to "Boeing 767-300 aircraft"
            tc.startsWith("B75") -> "B752" to "Boeing 757-200 aircraft"
            tc.startsWith("B73") || tc.startsWith("B38") || tc.startsWith("B39") -> "B738" to "Boeing 737-800 aircraft"
            tc.startsWith("A32") || tc.startsWith("A31") || tc.startsWith("A20") || tc.startsWith("A21") -> "A320" to "Airbus A320 aircraft"
            tc.startsWith("C91") -> "C919" to "COMAC C919 aircraft"
            tc.startsWith("C90") || tc.startsWith("ARJ") -> "C909" to "COMAC ARJ21 C909 aircraft"
            else -> tc to "$tc commercial aircraft"
        }
    }

    suspend fun loadPhoto(context: Context, typeCode: String): Bitmap? {
        val (cacheKey, searchQuery) = resolveQuery(typeCode) ?: return null

        memoryCache.get(cacheKey)?.let { return it }

        val now = System.currentTimeMillis()
        val retryAfter = failedUntilMs[cacheKey] ?: 0L
        if (now < retryAfter) return null

        return withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "aircraft_photos_v2").apply { mkdirs() }
            val diskFile = File(cacheDir, "$cacheKey.jpg")
            if (diskFile.exists() && diskFile.length() > 1500L) {
                val bmp = BitmapFactory.decodeFile(diskFile.absolutePath)
                if (bmp != null) {
                    memoryCache.put(cacheKey, bmp)
                    return@withContext bmp
                }
            }

            // China-direct fast Bing thumbnail endpoints (no proxy needed, ~150-400ms)
            val encoded = URLEncoder.encode(searchQuery, "UTF-8")
            val candidateUrls = listOf(
                "https://tse1-mm.cn.bing.net/th?q=$encoded&w=560&h=320&c=7&rs=1&p=0",
                "https://cn.bing.com/th?q=$encoded&w=560&h=320&c=7&rs=1&p=0"
            )

            for (url in candidateUrls) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", BROWSER_UA)
                        .header("Accept", "image/jpeg,image/webp,image/*,*/*")
                        .build()

                    val bytes = client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val ct = resp.header("Content-Type").orEmpty()
                        if (!ct.startsWith("image/")) return@use null
                        resp.body?.bytes()
                    }

                    if (bytes != null && bytes.size > 1500) {
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null && bmp.width >= 100 && bmp.height >= 60) {
                            runCatching {
                                FileOutputStream(diskFile).use { it.write(bytes) }
                            }
                            memoryCache.put(cacheKey, bmp)
                            return@withContext bmp
                        }
                    }
                } catch (_: Exception) {
                    // Try next mirror
                }
            }

            failedUntilMs[cacheKey] = System.currentTimeMillis() + 3 * 60 * 1000L
            null
        }
    }
}
