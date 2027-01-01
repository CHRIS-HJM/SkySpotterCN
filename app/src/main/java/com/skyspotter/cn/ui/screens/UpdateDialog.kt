package com.skyspotter.cn.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skyspotter.cn.data.AppReleaseInfo
import com.skyspotter.cn.data.AppUpdater
import com.skyspotter.cn.ui.components.tabularNumberStyle
import com.skyspotter.cn.ui.theme.LocalApplePalette
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun UpdateDialog(
    currentVersion: String,
    release: AppReleaseInfo,
    onDismiss: () -> Unit,
    onSkipVersion: (String) -> Unit
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isDownloading by remember { mutableStateOf(false) }
    var activeRouteName by remember { mutableStateOf("国内加速线路") }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(release.apkSizeBytes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val progressFraction = if (totalBytes > 0L) {
        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface)
                .border(0.5.dp, palette.hairline, RoundedCornerShape(22.dp))
                .padding(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdateAlt,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "发现新版本 v${release.versionName}",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    val sizeText = if (release.apkSizeBytes > 0) " · ${formatMb(release.apkSizeBytes)}" else ""
                    Text(
                        text = "当前 v$currentVersion$sizeText · 免代理国内加速",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                if (!isDownloading) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(palette.groupedBackground)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Release notes container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp, max = 220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.groupedBackground)
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(13.dp)
            ) {
                Text(
                    text = "本次更新说明",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = release.releaseNotes,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }

            // Live download route & progress bar
            if (isDownloading) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$activeRouteName 下载中",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = if (totalBytes > 0L) {
                            "${(progressFraction * 100).toInt()}% · ${formatMb(downloadedBytes)} / ${formatMb(totalBytes)}"
                        } else formatMb(downloadedBytes),
                        style = tabularNumberStyle(12, FontWeight.SemiBold, palette.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(palette.hairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = errorMsg!!,
                    color = palette.destructive,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.groupedBackground)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(12.dp))
                        .clickable(enabled = !isDownloading) {
                            val url = AppUpdater.bestBrowserDownloadUrl(release)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "浏览器加速下载",
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDownloading) palette.accent.copy(alpha = 0.55f) else palette.accent)
                        .clickable(enabled = !isDownloading && (release.apkDownloadUrl != null || release.cnApkUrls.isNotEmpty())) {
                            errorMsg = null
                            isDownloading = true
                            downloadedBytes = 0L
                            scope.launch {
                                val res = AppUpdater.downloadApk(
                                    context = context,
                                    release = release,
                                    preferChinaMirror = true
                                ) { prog ->
                                    activeRouteName = prog.routeName
                                    downloadedBytes = prog.downloadedBytes
                                    if (prog.totalBytes > 0) totalBytes = prog.totalBytes
                                }
                                isDownloading = false
                                res.onSuccess { file ->
                                    val ok = AppUpdater.launchApkInstaller(context, file)
                                    if (!ok) {
                                        errorMsg = "安装包已下载完成，但未能拉起系统安装器，请点左侧「浏览器加速下载」"
                                    }
                                }.onFailure { err ->
                                    errorMsg = "下载失败（${err.message ?: "网络异常"}），可点左侧「浏览器加速下载」"
                                }
                            }
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDownloading) "下载中..." else "国内加速下载安装",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!isDownloading) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSkipVersion(release.versionName)
                            onDismiss()
                        }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "暂不更新此版本",
                        color = palette.textTertiary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
