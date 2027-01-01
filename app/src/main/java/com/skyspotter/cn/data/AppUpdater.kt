package com.skyspotter.cn.data

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val currentVersion: String, val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdater {
    const val GITHUB_OWNER = "CHRIS-HJM"
    const val GITHUB_REPO = "SkySpotterCN"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
    private const val LATEST_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun currentVersionName(context: Context): String {
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.2.0"
        }.getOrDefault("1.2.0")
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVer = currentVersionName(context)
        try {
            val req = Request.Builder()
                .url(LATEST_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SkySpotterCN/$currentVer (Android)")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("检查更新失败（HTTP ${resp.code}），可前往 GitHub 查看")
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val remoteVer = normalizeVersion(tag)
                if (remoteVer.isBlank()) {
                    return@withContext UpdateCheckResult.Error("未解析到远端版本号")
                }

                val title = json.optString("name", "").ifBlank { "天际雷达 $tag" }
                val notes = json.optString("body", "").trim().ifBlank { "包含体验优化与问题修复。" }
                val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL }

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

                val info = AppReleaseInfo(
                    versionName = remoteVer,
                    title = title,
                    releaseNotes = cleanReleaseNotes(notes),
                    releasePageUrl = htmlUrl,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize
                )

                if (isRemoteNewer(currentVer, remoteVer)) {
                    UpdateCheckResult.UpdateAvailable(currentVer, info)
                } else {
                    UpdateCheckResult.UpToDate(currentVer, remoteVer)
                }
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error("无法连接 GitHub 检查更新，请检查网络或稍后再试")
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("该版本未附带 APK 安装包"))

        try {
            val updatesDir = File(context.cacheDir, "updates").apply {
                mkdirs()
                // Clean old cached APKs to save phone storage
                listFiles()?.forEach { old -> runCatching { old.delete() } }
            }
            val targetFile = File(updatesDir, "SkySpotterCN-v${release.versionName}.apk")

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SkySpotterCN/${currentVersionName(context)} (Android)")
                .build()

            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("下载失败（HTTP ${resp.code}）"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("下载响应为空"))
                val total = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes
                var downloaded = 0L
                var lastReportMs = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 100L) {
                                lastReportMs = now
                                withContext(Dispatchers.Main) {
                                    onProgress(downloaded, total)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                withContext(Dispatchers.Main) {
                    onProgress(downloaded, if (total > 0) total else downloaded)
                }
            }

            if (targetFile.length() < 100_000L) {
                targetFile.delete()
                return@withContext Result.failure(IllegalStateException("下载的安装包不完整"))
            }
            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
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

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")

    fun isRemoteNewer(current: String, remote: String): Boolean {
        val curParts = normalizeVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
        val remParts = normalizeVersion(remote).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(curParts.size, remParts.size)
        for (i in 0 until maxLen) {
            val c = curParts.getOrElse(i) { 0 }
            val r = remParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun cleanReleaseNotes(raw: String): String = raw
        .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
        .replace("**", "")
        .replace("``", "")
        .replace("`", "")
        .trim()
}
