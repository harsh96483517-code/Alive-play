package com.aliveplay.tv.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.aliveplay.tv.ui.theme.LocalAccent
import kotlin.math.sin

/**
 * Flowing wave shown for audio-only files. Its height follows the real loudness measured by
 * AudioLevelProcessor; when paused it settles to a flat line.
 */
@Composable
fun AudioWave(level: () -> Float, playing: Boolean, title: String, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    var phase by remember { mutableFloatStateOf(0f) }
    var amp by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playing) {
        while (true) {
            withFrameNanos { t ->
                val target = if (playing) level().coerceIn(0f, 1f) else 0f
                amp += (target - amp) * 0.2f
                if (playing) phase = ((t / 1_000_000L) % 100_000L) / 1000f * 3f
            }
        }
    }

    Box(
        modifier.background(Brush.verticalGradient(listOf(Color(0xFF0B0F1A), Color(0xFF04060C)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.fillMaxWidth().height(260.dp)) {
                val w = size.width
                val h = size.height
                val mid = h / 2f
                val pi = Math.PI.toFloat()
                val steps = 120
                for (layer in 0 until 3) {
                    val path = Path()
                    val scale = 1f - layer * 0.28f
                    val freq = 5f + layer * 2.5f
                    val speed = 1f + layer * 0.45f
                    for (s in 0..steps) {
                        val nx = s / steps.toFloat()
                        val fade = sin(nx * pi) // calm at both edges
                        val y = mid + sin(nx * freq * pi + phase * speed) * (h * 0.42f) * (0.04f + amp) * scale * fade
                        if (s == 0) path.moveTo(nx * w, y) else path.lineTo(nx * w, y)
                    }
                    drawPath(path, accent.copy(alpha = 0.95f - layer * 0.3f), style = Stroke((5 - layer).dp.toPx(), cap = StrokeCap.Round))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 64.dp),
            )
        }
    }
}
