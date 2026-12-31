package com.skyspotter.cn.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.skyspotter.cn.R
import com.skyspotter.cn.model.BuiltinSound

class SoundManager(private val context: Context) {
    private var previewPlayer: MediaPlayer? = null

    fun resolveUri(soundSpec: String): Uri? {
        if (soundSpec == BuiltinSound.SILENT.id || soundSpec.isBlank()) return null
        val rawRes = when (soundSpec) {
            BuiltinSound.CABIN_CHIME.id -> R.raw.chime_cabin
            BuiltinSound.RADAR_PING.id -> R.raw.radar_ping
            BuiltinSound.GLASS_DROP.id -> R.raw.glass_drop
            BuiltinSound.SOFT_PULSE.id -> R.raw.soft_pulse
            else -> null
        }
        return if (rawRes != null) {
            Uri.parse("android.resource://${context.packageName}/$rawRes")
        } else {
            runCatching { Uri.parse(soundSpec) }.getOrNull()
        }
    }

    fun labelFor(soundSpec: String, customLabels: Map<String, String>): String {
        BuiltinSound.entries.firstOrNull { it.id == soundSpec }?.let { return it.label }
        customLabels[soundSpec]?.takeIf { it.isNotBlank() }?.let { return "自定义 · $it" }
        return "本地自定义音效"
    }

    fun queryDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.substringBeforeLast('.') ?: "自定义音频"
    }

    fun preview(soundSpec: String) {
        stopPreview()
        val uri = resolveUri(soundSpec) ?: return
        runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(context, uri)
            mp.setOnCompletionListener {
                it.release()
                if (previewPlayer === it) previewPlayer = null
            }
            mp.setOnErrorListener { player, _, _ ->
                player.release()
                if (previewPlayer === player) previewPlayer = null
                true
            }
            mp.prepare()
            mp.start()
            previewPlayer = mp
        }
    }

    fun stopPreview() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
    }
}
