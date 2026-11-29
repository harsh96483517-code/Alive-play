package com.aliveplay.tv.ui.settings
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.tv.material3.Text
import com.aliveplay.tv.ui.components.FocusSurface
import com.aliveplay.tv.ui.components.LoadingSpinner
import com.aliveplay.tv.ui.components.ScreenBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class CodecRow(val name: String, val status: String, val ok: Boolean)

private val CODECS = listOf(
    "H.264 / AVC" to MimeTypes.VIDEO_H264, "H.265 / HEVC" to MimeTypes.VIDEO_H265, "AV1" to MimeTypes.VIDEO_AV1,
    "VP8" to MimeTypes.VIDEO_VP8, "VP9" to MimeTypes.VIDEO_VP9, "MPEG-2" to MimeTypes.VIDEO_MPEG2,
    "MPEG-4" to MimeTypes.VIDEO_MP4V, "VC-1" to MimeTypes.VIDEO_VC1,
    "MP3" to MimeTypes.AUDIO_MPEG, "AAC" to MimeTypes.AUDIO_AAC, "AC3" to MimeTypes.AUDIO_AC3,
    "E-AC3" to MimeTypes.AUDIO_E_AC3, "DTS" to MimeTypes.AUDIO_DTS, "DTS-HD" to MimeTypes.AUDIO_DTS_HD,
    "TrueHD" to MimeTypes.AUDIO_TRUEHD, "FLAC" to MimeTypes.AUDIO_FLAC, "Opus" to MimeTypes.AUDIO_OPUS,
    "Vorbis" to MimeTypes.AUDIO_VORBIS,
)

private fun probe(): List<CodecRow> = CODECS.map { (name, mime) ->
    try {
        val infos = MediaCodecUtil.getDecoderInfos(mime, false, false)
        when {
            infos.isEmpty() -> CodecRow(name, "No decoder on this device", false)
            infos.any { it.hardwareAccelerated && !it.softwareOnly } -> CodecRow(name, "Hardware decoder", true)
            else -> CodecRow(name, "Software decoder only", true)
        }
    } catch (e: Exception) {
        CodecRow(name, "Could not query", false)
    }
}

@Composable
fun CodecReportScreen() {
    val rows by produceState<List<CodecRow>?>(null) { value = withContext(Dispatchers.Default) { probe() } }
    ScreenBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            Text("Codec report", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                "Reported by this device's decoders. Containers handled natively: MP4, MKV, WebM, MOV, TS/MTS/M2TS, FLV, MPG/MPEG/VOB, 3GP, OGG. " +
                    "AVI, WMV and OGV (Theora) need an FFmpeg extension that is not bundled, so those files may be rejected.",
                color = Color(0xFFA0A8BC), fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
            val list = rows
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingSpinner() }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(8.dp)) {
                    items(list) { r ->
                        FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(50)) {
                            Row(Modifier.padding(horizontal = 32.dp, vertical = 12.dp)) {
                                Text(r.name, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
                                Text(r.status, color = if (r.ok) Color(0xFF69F0AE) else Color(0xFFFF8A80), fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
