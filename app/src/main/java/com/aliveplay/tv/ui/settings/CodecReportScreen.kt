package com.aliveplay.tv.ui.settings

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.tv.material3.Text
import com.aliveplay.tv.ui.components.FocusSurface
import com.aliveplay.tv.ui.components.LoadingSpinner
import com.aliveplay.tv.ui.components.ScreenBackground
import com.aliveplay.tv.ui.theme.LocalAccent
import com.aliveplay.tv.util.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class CodecRow(val name: String, val status: String, val detail: String, val ok: Boolean)

private val CODECS = listOf(
    "H.264 / AVC" to MimeTypes.VIDEO_H264, "H.265 / HEVC" to MimeTypes.VIDEO_H265, "AV1" to MimeTypes.VIDEO_AV1,
    "VP8" to MimeTypes.VIDEO_VP8, "VP9" to MimeTypes.VIDEO_VP9, "MPEG-2" to MimeTypes.VIDEO_MPEG2,
    "MPEG-4" to MimeTypes.VIDEO_MP4V, "VC-1" to MimeTypes.VIDEO_VC1,
    "MP3" to MimeTypes.AUDIO_MPEG, "AAC" to MimeTypes.AUDIO_AAC, "AC3" to MimeTypes.AUDIO_AC3,
    "E-AC3" to MimeTypes.AUDIO_E_AC3, "DTS" to MimeTypes.AUDIO_DTS, "DTS-HD" to MimeTypes.AUDIO_DTS_HD,
    "TrueHD" to MimeTypes.AUDIO_TRUEHD, "FLAC" to MimeTypes.AUDIO_FLAC, "Opus" to MimeTypes.AUDIO_OPUS,
    "Vorbis" to MimeTypes.AUDIO_VORBIS,
)

private val SIZE_RANKS = listOf("below 720p", "720p", "1080p", "4K", "8K")

/** Highest size class any decoder for this codec reports through isSizeSupported(). */
private fun resolutionClass(infos: List<MediaCodecInfo>): String {
    var best = -1
    for (info in infos) {
        val vc = info.capabilities?.videoCapabilities ?: continue
        val rank = when {
            vc.isSizeSupported(7680, 4320) -> 4
            vc.isSizeSupported(3840, 2160) -> 3
            vc.isSizeSupported(1920, 1080) -> 2
            vc.isSizeSupported(1280, 720) -> 1
            else -> 0
        }
        if (rank > best) best = rank
    }
    return if (best >= 0) "up to ${SIZE_RANKS[best]}" else ""
}

private fun probe(): List<CodecRow> = CODECS.map { (name, mime) ->
    try {
        val infos = MediaCodecUtil.getDecoderInfos(mime, false, false)
        if (infos.isEmpty()) {
            CodecRow(name, "No decoder", "", false)
        } else {
            val hw = infos.any { it.hardwareAccelerated && !it.softwareOnly }
            val size = if (mime.startsWith("video/")) resolutionClass(infos) else ""
            CodecRow(name, if (hw) "Hardware" else "Software only", listOf(infos.first().name, size).filter { it.isNotBlank() }.joinToString("  •  "), true)
        }
    } catch (e: Exception) {
        CodecRow(name, "Could not query", "", false)
    }
}

private fun hdrSupport(ctx: Context): String {
    if (Build.VERSION.SDK_INT < 24) return "Unknown (Android 6)"
    val display = (ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)
        ?: return "Unknown"
    val types = display.hdrCapabilities?.supportedHdrTypes ?: return "None reported"
    if (types.isEmpty()) return "SDR only"
    return types.joinToString(", ") {
        when (it) { 1 -> "Dolby Vision"; 2 -> "HDR10"; 3 -> "HLG"; 4 -> "HDR10+"; else -> "type $it" }
    }
}

@Composable
fun CodecReportScreen() {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val rows by produceState<List<CodecRow>?>(null) { value = withContext(Dispatchers.Default) { probe() } }
    val device = remember {
        listOf(
            "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Media3" to MediaLibraryInfo.VERSION,
            "HDR" to hdrSupport(ctx),
        )
    }
    val errors = remember { AppLog.snapshot().filter { it.contains(" E/Player ") }.take(5) }

    ScreenBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            Text("Codec diagnostics", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                "Reported by this device. Containers read natively: MP4, MKV, WebM, MOV, TS/MTS/M2TS, FLV, MPG/MPEG/VOB, 3GP, OGG. " +
                    "AVI, WMV and OGV need an FFmpeg extension that is not bundled. A listed decoder does not guarantee every profile or bit depth.",
                color = Color(0xFFA0A8BC), fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
            val list = rows
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingSpinner() }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(8.dp)) {
                    item { Header("DEVICE", accent) }
                    items(device) { (k, v) -> InfoRow(k, v, "", Color(0xFFA0A8BC)) }
                    item { Header("DECODERS", accent) }
                    items(list) { r -> InfoRow(r.name, r.status, r.detail, if (r.ok) Color(0xFF69F0AE) else Color(0xFFFF8A80)) }
                    item { Header("RECENT PLAYBACK ERRORS", accent) }
                    if (errors.isEmpty()) item { InfoRow("None this session", "", "", Color(0xFFA0A8BC)) }
                    else items(errors) { line -> InfoRow(line, "", "", Color(0xFFFFB4AB)) }
                }
            }
        }
    }
}

@Composable
private fun Header(text: String, accent: Color) {
    Text(text, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 12.dp, start = 8.dp))
}

@Composable
private fun InfoRow(left: String, right: String, detail: String, rightColor: Color) {
    FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(36.dp)) {
        Column(Modifier.padding(horizontal = 32.dp, vertical = 12.dp)) {
            Row {
                Text(left, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 2)
                if (right.isNotBlank()) Text(right, color = rightColor, fontSize = 16.sp)
            }
            if (detail.isNotBlank()) Text(detail, color = Color(0xFFA0A8BC), fontSize = 13.sp)
        }
    }
}
