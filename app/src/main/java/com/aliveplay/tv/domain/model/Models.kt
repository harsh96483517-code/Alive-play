package com.aliveplay.tv.domain.model

import com.aliveplay.tv.data.db.VideoEntity
import java.util.Locale

enum class AspectMode(val label: String) { FIT("Fit"), FILL("Fill"), ZOOM("Zoom") }
enum class RepeatPlayMode(val label: String) { OFF("Off"), ONE("One"), ALL("All"), SHUFFLE("Shuffle") }
enum class SortField(val label: String) { NAME("Name"), DATE("Date"), DURATION("Duration"), SIZE("Size") }

data class AppSettings(
    val skipSeconds: Int = 10,
    val defaultSpeed: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val resumePlayback: Boolean = true,
    val aspectMode: AspectMode = AspectMode.FIT,
    val preferHardwareDecoding: Boolean = true,
    val decoderFallback: Boolean = true,
    val subtitleSizeSp: Int = 24,
    val subtitleColor: Long = 0xFFFFFFFFL,
    val subtitleBackground: Long = 0x99000000L,
    val subtitleDelayMs: Long = 0L,
    val preferredAudioLang: String = "",
    val preferredSubtitleLang: String = "",
    val skipSilence: Boolean = false,
    val networkTimeoutSec: Int = 15,
    val accentColor: Long = 0xFF5B8CFFL,
    val updateRepo: String = "",
    val autoUpdateCheck: Boolean = false,
    val repeatMode: RepeatPlayMode = RepeatPlayMode.OFF,
    val subtitlePosition: Float = 0.08f,
    val subtitleOutline: Boolean = true,
)

object Presets {
    val skipValues = listOf(5, 10, 15, 20, 30, 60)
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    val subtitleSizes = listOf(16, 20, 24, 28, 32, 40, 48)
    val subtitleColors = listOf("White" to 0xFFFFFFFFL, "Yellow" to 0xFFFFEB3BL, "Cyan" to 0xFF00E5FFL, "Green" to 0xFF69F0AEL)
    val subtitleBackgrounds = listOf("None" to 0x00000000L, "Semi-transparent" to 0x99000000L, "Solid" to 0xFF000000L)
    val delays = listOf(0L, 500L, 1000L, 2000L, 3000L, 5000L)
    val languages = listOf("" to "Auto", "en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French", "de" to "German", "ja" to "Japanese", "ko" to "Korean", "ar" to "Arabic", "ru" to "Russian")
    val timeouts = listOf(10, 15, 30, 60)
    val subtitlePositions = listOf("Low" to 0.02f, "Normal" to 0.08f, "High" to 0.16f)
    val accents = listOf("Blue" to 0xFF5B8CFFL, "Purple" to 0xFF9B7BFFL, "Teal" to 0xFF2EC4B6L, "Orange" to 0xFFFF9F43L, "Rose" to 0xFFFF6B8BL)
}

data class SubFile(val name: String, val uri: String)

data class PlayItem(
    val uri: String,
    val title: String,
    val videoId: Long,
    val subtitles: List<SubFile>,
    val startMs: Long,
    val sizeBytes: Long,
    val headers: Map<String, String>,
)

private val tvRegex = Regex("(?i)(s\\d{1,2}[ ._-]?e\\d{1,3}|\\b\\d{1,2}x\\d{2}\\b|season[ ._-]?\\d+)")
fun VideoEntity.isTvShow(): Boolean = tvRegex.containsMatchIn(title)

fun fmtDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%d:%02d", m, sec)
}

fun fmtSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
    else -> String.format(Locale.US, "%.0f MB", bytes / 1048576.0)
}

fun VideoEntity.displayTitle(): String = title.substringBeforeLast('.').ifBlank { title }

fun VideoEntity.meta(): String = listOfNotNull(
    durationMs.takeIf { it > 0 }?.let { fmtDuration(it) },
    fmtSize(sizeBytes).ifBlank { null },
).joinToString(" • ")

private val audioExt = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus")

/** True for music files (by extension). WebM stays a video type; audio-only WebM plays with the wave automatically. */
fun VideoEntity.isAudio(): Boolean = title.substringAfterLast('.', "").lowercase() in audioExt
