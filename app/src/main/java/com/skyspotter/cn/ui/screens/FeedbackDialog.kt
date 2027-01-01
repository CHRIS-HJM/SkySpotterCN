package com.skyspotter.cn.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skyspotter.cn.model.AppSettings
import com.skyspotter.cn.ui.components.AppleSegmentedControl
import com.skyspotter.cn.ui.components.tabularNumberStyle
import com.skyspotter.cn.ui.theme.LocalApplePalette

const val AUTHOR_NAME = "哈基马"
const val AUTHOR_QQ = "1950172140"

private enum class FeedbackCategory(val label: String) {
    BUG("问题反馈"),
    LIVERY("彩绘补充"),
    IDEA("功能建议")
}

@Composable
fun FeedbackDialog(
    settings: AppSettings,
    onDismiss: () -> Unit
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current

    var category by remember { mutableStateOf(FeedbackCategory.BUG) }
    var draft by remember { mutableStateOf("") }

    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
    }

    val envSummary = remember(appVersion, settings.selectedAirportIata, settings.mapSource) {
        "v$appVersion · Android ${Build.VERSION.RELEASE} · ${settings.selectedAirportIata} · ${settings.mapSource.label}"
    }

    fun buildFeedbackMessage(): String {
        val body = draft.trim().ifEmpty { "（请在此补充具体现象或建议）" }
        return buildString {
            appendLine("【天际雷达 · ${category.label}】")
            appendLine(body)
            appendLine("---")
            appendLine("版本：v$appVersion | 系统：Android ${Build.VERSION.RELEASE} (${Build.MODEL})")
            appendLine("机场：${settings.selectedAirportIata} | 地图：${settings.mapSource.label} | 演练：${if (settings.demoSimulationMode) "开" else "关"}")
        }.trim()
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "反馈问题",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "地图、航班识别、彩绘库补充或功能建议",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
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

            Spacer(Modifier.height(14.dp))

            // Author & QQ Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.groupedBackground)
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "作者：$AUTHOR_NAME",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "QQ ",
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = AUTHOR_QQ,
                            style = tabularNumberStyle(16, FontWeight.SemiBold, palette.textPrimary)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .border(0.5.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                        .clickable {
                            copyToClipboard(context, "作者 QQ", AUTHOR_QQ)
                            Toast.makeText(context, "已复制 QQ：$AUTHOR_QQ", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "复制 QQ",
                        color = palette.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Category Switcher
            AppleSegmentedControl(
                options = FeedbackCategory.entries,
                selected = category,
                labelOf = { it.label },
                onSelect = { category = it }
            )

            Spacer(Modifier.height(10.dp))

            // Optional feedback note input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp, max = 140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.groupedBackground)
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = when (category) {
                            FeedbackCategory.BUG -> "简述遇到的问题（如机场、地图源或通知异常，可选）"
                            FeedbackCategory.LIVERY -> "填写想补充的注册号、机型与彩绘名称（可选）"
                            FeedbackCategory.IDEA -> "写下希望新增或优化的功能（可选）"
                        },
                        color = palette.textTertiary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(8.dp))

            // Environment metadata preview
            Text(
                text = "附带环境：$envSummary",
                color = palette.textTertiary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )

            Spacer(Modifier.height(16.dp))

            // Actions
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
                        .clickable {
                            copyToClipboard(context, "天际雷达反馈内容", buildFeedbackMessage())
                            Toast.makeText(
                                context,
                                "已复制反馈内容，可粘贴发送给 QQ $AUTHOR_QQ",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "复制反馈模板",
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accent)
                        .clickable {
                            if (draft.isNotBlank()) {
                                copyToClipboard(context, "天际雷达反馈内容", buildFeedbackMessage())
                            } else {
                                copyToClipboard(context, "作者 QQ", AUTHOR_QQ)
                            }
                            openAuthorQq(context, hasDraft = draft.isNotBlank())
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "打开 QQ 联系",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun openAuthorQq(context: Context, hasDraft: Boolean) {
    val uris = listOf(
        "mqqwpa://im/chat?chat_type=wpa&uin=$AUTHOR_QQ&version=1&src_type=web",
        "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$AUTHOR_QQ&card_type=person&source=qrcode"
    )
    for (uri in uris) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (hasDraft) {
                Toast.makeText(context, "反馈内容已复制，可直接粘贴发送", Toast.LENGTH_SHORT).show()
            }
            return
        } catch (_: ActivityNotFoundException) {
            // Try next URI scheme
        } catch (_: Exception) {
            // Fallback below
        }
    }
    Toast.makeText(
        context,
        if (hasDraft) "未检测到 QQ，反馈内容已复制，请手动添加 QQ $AUTHOR_QQ"
        else "未检测到 QQ，已复制 QQ 号 $AUTHOR_QQ",
        Toast.LENGTH_LONG
    ).show()
}
