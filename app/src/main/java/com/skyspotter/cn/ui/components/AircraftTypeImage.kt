package com.skyspotter.cn.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.data.AircraftPhotoLoader
import com.skyspotter.cn.data.ExactAircraftPhoto
import com.skyspotter.cn.ui.theme.LocalApplePalette

/**
 * Displays ONLY a verified real photograph of THIS EXACT AIRFRAME (matched by registration / hex / FR24 ID).
 * When no exact photo is found — or when online photo loading is disabled — renders NOTHING at all
 * (no generic same-model stock photos, no mismatched airlines, no empty placeholder boxes).
 */
@Composable
fun ExactAircraftPhotoView(
    registration: String?,
    hex: String? = null,
    fr24Id: String? = null,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 132.dp,
    cornerRadius: Dp = 13.dp,
    compact: Boolean = false
) {
    val palette = LocalApplePalette.current
    val context = LocalContext.current

    var photo by remember(registration, hex, fr24Id, enabled) {
        mutableStateOf<ExactAircraftPhoto?>(null)
    }

    LaunchedEffect(registration, hex, fr24Id, enabled) {
        photo = if (enabled) {
            AircraftPhotoLoader.loadExactPhoto(
                context = context,
                registration = registration,
                hex = hex,
                fr24Id = fr24Id
            )
        } else {
            null
        }
    }

    AnimatedVisibility(
        visible = photo != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val loaded = photo ?: return@AnimatedVisibility
        Box(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .border(0.5.dp, palette.hairline, RoundedCornerShape(cornerRadius))
        ) {
            Image(
                bitmap = loaded.bitmap.asImageBitmap(),
                contentDescription = registration?.ifBlank { "原机实拍" } ?: "原机实拍",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle bottom gradient scrim for clean credit & registration readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.58f)
                            )
                        )
                    )
            )
            if (!compact) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val regLabel = registration?.trim()?.uppercase().orEmpty()
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.58f))
                            .padding(horizontal = 7.dp, vertical = 2.5.dp)
                    ) {
                        Text(
                            text = if (regLabel.isNotBlank()) "$regLabel · 本机实拍" else "本机实拍",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    if (!loaded.photographer.isNullOrBlank()) {
                        Text(
                            text = "© ${loaded.photographer}",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
