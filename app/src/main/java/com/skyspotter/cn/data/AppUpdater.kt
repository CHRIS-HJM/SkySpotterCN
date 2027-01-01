package com.skyspotter.cn.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Collections
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val cnApkUrls: List<String> = emptyList(),
    val mirrorPrefixes: List<String> = emptyList(),
    val checkChannelName: String = "国内加速节点"
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val currentVersion: String, val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestVersion: String, val channelName: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

data class DownloadProgress(
    val routeName: String,
    val downloadedBytes: Long,
    val totalBytes: Long
)

object AppUpdater {
    const val GITHUB_OWNER = "CHRIS-HJM"
    const val GITHUB_REPO = "SkySpotterCN"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
    private const val LATEST_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    private const val RAW_MANIFEST_URL = "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/main/update/latest.json"

    // Live-verified China-direct GitHub release acceleration prefixes
    private val defaultChinaMirrors = listOf(
        "国内加速线路 1" to "https://hk.gh-proxy.com/",
        "国内加速线路 2" to "https://gh-proxy.com/",
        "国内加速线路 3" to "https://v6.gh-proxy.com/",
        "国内加速线路 4" to "https://ghfile.geekertao.top/"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun currentVersionName(context: Context): String {
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.2.1"
        }.getOrDefault("1.2.1")
    }

    /**
     * Queries China-direct CDN/mirror manifests and GitHub API in parallel,
     * selecting the newest valid release so users in Mainland China can check
     * updates reliably without any VPN/proxy.
     */
    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVer = currentVersionName(context)
        val ua = "SkySpotterCN/$currentVer (Android)"
        val cacheBuster = System.currentTimeMillis() / 60_000L

        val manifestEndpoints = listOf(
            "香港加速节点" to "https://hk.gh-proxy.com/$RAW_MANIFEST_URL?t=$cacheBuster",
            "国内加速节点" to "https://gh-proxy.com/$RAW_MANIFEST_URL?t=$cacheBuster",
            "Fastly CDN" to "https://fastly.jsdelivr.net/gh/$GITHUB_OWNER/$GITHUB_REPO@main/update/latest.json",
            "GCore CDN" to "https://gcore.jsdelivr.net/gh/$GITHUB_OWNER/$GITHUB_REPO@main/update/latest.json",
            "jsDelivr CDN" to "https://cdn.jsdelivr.net/gh/$GITHUB_OWNER/$GITHUB_REPO@main/update/latest.json"
        )

        val candidates = Collections.synchronizedList(mutableListOf<AppReleaseInfo>())

        coroutineScope {
            val jobs = mutableListOf<Job>()

            for ((label, url) in manifestEndpoints) {
                jobs += launch {
                    fetchManifestJson(url, label, ua)?.let { candidates.add(it) }
                }
            }

            // Also query official GitHub Releases API in parallel (catches manual web releases too)
            jobs += launch {
                fetchGithubReleaseApi(ua)?.let { candidates.add(it) }
            }

            // Wait up to 7 seconds total so slow/blocked nodes never stall China users
            withTimeoutOrNull(7_000L) {
                jobs.joinAll()
            }
            jobs.forEach { it.cancel() }
        }

        if (candidates.isEmpty()) {
            return@withContext UpdateCheckResult.Error("暂无法连接国内更新节点或 GitHub，请检查网络后重试")
        }

        // Pick the newest version reported across all reachable nodes; prefer manifest entries with cnApkUrls/mirrors on tie
        val best = candidates.maxWithOrNull { a, b ->
            val cmp = compareVersions(a.versionName, b.versionName)
            if (cmp != 0) cmp
            else (a.cnApkUrls.size + a.mirrorPrefixes.size).compareTo(b.cnApkUrls.size + b.mirrorPrefixes.size)
        } ?: return@withContext UpdateCheckResult.Error("未解析到有效版本信息")

        if (isRemoteNewer(currentVer, best.versionName)) {
            UpdateCheckResult.UpdateAvailable(currentVer, best)
        } else {
            UpdateCheckResult.UpToDate(currentVer, best.versionName, best.checkChannelName)
        }
    }

    /**
     * Builds an ordered list of download routes (China-direct first, GitHub direct as fallback).
     */
    fun buildDownloadRoutes(release: AppReleaseInfo, preferChinaMirror: Boolean = true): List<Pair<String, String>> {
        val routes = LinkedHashMap<String, String>() // url -> label (preserves order, deduplicates)

        // 1. Explicit China direct APK URLs configured in latest.json (e.g. Gitee / OSS / cloud drive)
        release.cnApkUrls.forEachIndexed { idx, url ->
            if (url.startsWith("http")) {
                routes[url] = "国内高速直链 ${idx + 1}"
            }
        }

        val rawApk = release.apkDownloadUrl?.takeIf { it.startsWith("http") }
        if (rawApk != null) {
            val isGithubReleaseUrl = rawApk.contains("github.com/", ignoreCase = true)
            if (preferChinaMirror && isGithubReleaseUrl) {
                // Dynamic mirror prefixes from latest.json (allows remote mirror updates without app release!)
                release.mirrorPrefixes.forEachIndexed { idx, prefix ->
                    val cleanPrefix = if (prefix.endsWith("/")) prefix else "$prefix/"
                    if (cleanPrefix.startsWith("http")) {
                        routes["$cleanPrefix$rawApk"] = "国内加速线路 ${idx + 1}"
                    }
                }
                // Built-in live-verified China GitHub mirrors
                for ((label, prefix) in defaultChinaMirrors) {
                    val proxied = "$prefix$rawApk"
                    if (!routes.containsKey(proxied)) {
                        routes[proxied] = label
                    }
                }
            }
            // Official GitHub direct route
            routes[rawApk] = "GitHub 官方直连"
        }

        return routes.entries.map { (url, label) -> label to url }
    }

    /**
     * Best URL to open in external browser for China users (prefers China accelerated APK link).
     */
    fun bestBrowserDownloadUrl(release: AppReleaseInfo): String {
        val routes = buildDownloadRoutes(release, preferChinaMirror = true)
        return routes.firstOrNull()?.second ?: release.releasePageUrl
    }

    /**
     * Downloads APK with automatic multi-line failover across China mirrors + ZIP/APK header verification.
     */
    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        preferChinaMirror: Boolean = true,
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val routes = buildDownloadRoutes(release, preferChinaMirror)
        if (routes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("该版本未附带 APK 安装包"))
        }

        val updatesDir = File(context.cacheDir, "updates").apply {
            mkdirs()
            listFiles()?.forEach { old -> runCatching { old.delete() } }
        }
        val targetFile = File(updatesDir, "SkySpotterCN-v${release.versionName}.apk")
        val ua = "SkySpotterCN/${currentVersionName(context)} (Android)"

        var lastError: String = "所有下载线路均未连通"

        for ((routeName, url) in routes) {
            try {
                if (targetFile.exists()) targetFile.delete()
                withContext(Dispatchers.Main) {
                    onProgress(DownloadProgress(routeName, 0L, release.apkSizeBytes))
                }

                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .header("Accept", "*/*")
                    .build()

                val success = downloadClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "$routeName HTTP ${resp.code}"
                        return@use false
                    }
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    if (ct.contains("text/html")) {
                        lastError = "$routeName 返回网页而非安装包"
                        return@use false
                    }
                    val body = resp.body ?: return@use false
                    val total = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes
                    var downloaded = 0L
                    var lastReportMs = 0L
                    var headerChecked = false

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break

                                // Verify genuine APK/ZIP magic bytes (PK\x03\x04) on first chunk
                                if (!headerChecked) {
                                    headerChecked = true
                                    val isZip = read >= 4 &&
                                        buffer[0] == 0x50.toByte() &&
                                        buffer[1] == 0x4B.toByte() &&
                                        buffer[2] == 0x03.toByte() &&
                                        buffer[3] == 0x04.toByte()
                                    if (!isZip) {
                                        lastError = "$routeName 文件校验未通过"
                                        return@use false
                                    }
                                }

                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 100L) {
                                    lastReportMs = now
                                    withContext(Dispatchers.Main) {
                                        onProgress(DownloadProgress(routeName, downloaded, total))
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    // Ensure downloaded size is sensible (> 1 MB and matches Content-Length if known)
                    val okSize = targetFile.length() > 1_000_000L &&
                        (total <= 0L || targetFile.length() >= (total * 0.98).toLong())
                    if (okSize) {
                        withContext(Dispatchers.Main) {
                            onProgress(DownloadProgress(routeName, targetFile.length(), targetFile.length()))
                        }
                        true
                    } else {
                        lastError = "$routeName 下载中断"
                        false
                    }
                }

                if (success) {
                    return@withContext Result.success(targetFile)
                }
            } catch (e: Exception) {
                lastError = "$routeName 异常: ${e.message ?: "连接超时"}"
            }
        }

        if (targetFile.exists()) targetFile.delete()
        Result.failure(IllegalStateException(lastError))
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun fetchManifestJson(url: String, channelName: String, ua: String): AppReleaseInfo? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept", "application/json,text/plain,*/*")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string()?.trim() ?: return null
                if (!body.startsWith("{")) return null
                val json = JSONObject(body)
                val ver = normalizeVersion(json.optString("versionName"))
                if (ver.isBlank()) return null

                val cnUrls = mutableListOf<String>()
                json.optJSONArray("cnApkUrls")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.startsWith("http") }?.let { cnUrls.add(it) }
                    }
                }

                val mirrors = mutableListOf<String>()
                json.optJSONArray("mirrorPrefixes")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.startsWith("http") }?.let { mirrors.add(it) }
                    }
                }

                AppReleaseInfo(
                    versionName = ver,
                    title = json.optString("title").ifBlank { "天际雷达 v$ver" },
                    releaseNotes = cleanReleaseNotes(json.optString("releaseNotes").ifBlank { "包含体验优化与问题修复。" }),
                    releasePageUrl = json.optString("releasePageUrl").ifBlank { RELEASES_PAGE_URL },
                    apkDownloadUrl = json.optString("apkUrl").takeIf { it.startsWith("http") },
                    apkSizeBytes = json.optLong("apkSizeBytes", 0L),
                    cnApkUrls = cnUrls,
                    mirrorPrefixes = mirrors,
                    checkChannelName = channelName
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchGithubReleaseApi(ua: String): AppReleaseInfo? {
        return try {
            val req = Request.Builder()
                .url(LATEST_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", ua)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val remoteVer = normalizeVersion(tag)
                if (remoteVer.isBlank()) return null

                var apkUrl: String? = null
                var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url").takeIf { it.startsWith("http") }
                            apkSize = a.optLong("size", 0L)
                            break
                        }
                    }
                }

                AppReleaseInfo(
                    versionName = remoteVer,
                    title = json.optString("name", "").ifBlank { "天际雷达 $tag" },
                    releaseNotes = cleanReleaseNotes(json.optString("body", "").ifBlank { "包含体验优化与问题修复。" }),
                    releasePageUrl = json.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL },
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    checkChannelName = "GitHub 官方"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")

    fun compareVersions(a: String, b: String): Int {
        val aParts = normalizeVersion(a).split(".").map { it.toIntOrNull() ?: 0 }
        val bParts = normalizeVersion(b).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isRemoteNewer(current: String, remote: String): Boolean =
        compareVersions(remote, current) > 0

    private fun cleanReleaseNotes(raw: String): String = raw
        .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
        .replace("**", "")
        .replace("``", "")
        .replace("`", "")
        .trim()
}
