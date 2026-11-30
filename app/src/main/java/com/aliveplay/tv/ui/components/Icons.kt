package com.aliveplay.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.aliveplay.tv.ui.theme.LocalAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Player icons drawn with Canvas on a 24x24 grid (no icon library needed). */
enum class AppIcon {
    PLAY, PAUSE, PREV, NEXT, REWIND, FORWARD, SPEED, ASPECT, AUDIO_TRACK, SUBTITLES,
    INFO, ROTATE, REPEAT, REPEAT_ONE, SHUFFLE, BRIGHTNESS, VOLUME, CLOSE
}

private fun DrawScope.tri(c: Color, u: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    val p = Path().apply { moveTo(x1 * u, y1 * u); lineTo(x2 * u, y2 * u); lineTo(x3 * u, y3 * u); close() }
    drawPath(p, c)
}

private fun DrawScope.ln(c: Color, u: Float, x1: Float, y1: Float, x2: Float, y2: Float, w: Float) =
    drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), strokeWidth = w * u, cap = StrokeCap.Round)

private fun DrawScope.arcS(c: Color, u: Float, l: Float, t: Float, r: Float, b: Float, start: Float, sweep: Float, w: Float) =
    drawArc(c, start, sweep, false, Offset(l * u, t * u), Size((r - l) * u, (b - t) * u), style = Stroke(w * u, cap = StrokeCap.Round))

private fun DrawScope.rectFill(c: Color, u: Float, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))

private fun DrawScope.rectStroke(c: Color, u: Float, x: Float, y: Float, w: Float, h: Float, r: Float, sw: Float) =
    drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u), style = Stroke(sw * u))

@Composable
fun AppIconView(icon: AppIcon, tint: Color, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        when (icon) {
            AppIcon.PLAY -> tri(tint, u, 8f, 5f, 8f, 19f, 19f, 12f)
            AppIcon.PAUSE -> { rectFill(tint, u, 6f, 5f, 4f, 14f, 1f); rectFill(tint, u, 14f, 5f, 4f, 14f, 1f) }
            AppIcon.PREV -> { tri(tint, u, 18f, 6f, 18f, 18f, 9f, 12f); rectFill(tint, u, 6f, 6f, 2f, 12f, 1f) }
            AppIcon.NEXT -> { tri(tint, u, 6f, 6f, 6f, 18f, 15f, 12f); rectFill(tint, u, 16f, 6f, 2f, 12f, 1f) }
            AppIcon.REWIND -> { tri(tint, u, 12f, 6f, 12f, 18f, 3f, 12f); tri(tint, u, 21f, 6f, 21f, 18f, 12f, 12f) }
            AppIcon.FORWARD -> { tri(tint, u, 12f, 6f, 12f, 18f, 21f, 12f); tri(tint, u, 3f, 6f, 3f, 18f, 12f, 12f) }
            AppIcon.SPEED -> { arcS(tint, u, 3f, 5f, 21f, 23f, 180f, 180f, 2f); ln(tint, u, 12f, 14f, 17f, 8f, 2f) }
            AppIcon.ASPECT -> { rectStroke(tint, u, 3f, 5f, 18f, 14f, 2f, 1.6f); rectFill(tint, u, 8f, 9f, 8f, 6f, 1f) }
            AppIcon.AUDIO_TRACK -> {
                drawCircle(tint, 3f * u, Offset(8f * u, 17f * u))
                ln(tint, u, 11f, 17f, 11f, 5f, 2f)
                ln(tint, u, 11f, 5f, 18f, 8f, 2f)
            }
            AppIcon.SUBTITLES -> {
                rectStroke(tint, u, 3f, 5f, 18f, 14f, 2f, 1.6f)
                rectFill(tint, u, 6f, 10f, 4f, 2f, 1f); rectFill(tint, u, 12f, 10f, 6f, 2f, 1f)
                rectFill(tint, u, 6f, 14f, 7f, 2f, 1f); rectFill(tint, u, 15f, 14f, 3f, 2f, 1f)
            }
            AppIcon.INFO -> {
                drawCircle(tint, 9f * u, Offset(12f * u, 12f * u), style = Stroke(2f * u))
                drawCircle(tint, 1.3f * u, Offset(12f * u, 8f * u))
                ln(tint, u, 12f, 11f, 12f, 17f, 2f)
            }
            AppIcon.ROTATE -> {
                arcS(tint, u, 4f, 4f, 20f, 20f, -60f, 280f, 2f)
                tri(tint, u, 7.8f, 4.6f, 4f, 5.3f, 7.8f, 8.5f)
            }
            AppIcon.REPEAT, AppIcon.REPEAT_ONE -> {
                rectStroke(tint, u, 4f, 7f, 16f, 10f, 4f, 2f)
                tri(tint, u, 14f, 4f, 14f, 10f, 19f, 7f)
                tri(tint, u, 10f, 14f, 10f, 20f, 5f, 17f)
                if (icon == AppIcon.REPEAT_ONE) ln(tint, u, 12f, 9.5f, 12f, 14.5f, 2f)
            }
            AppIcon.SHUFFLE -> {
                ln(tint, u, 4f, 6f, 9f, 6f, 2f); ln(tint, u, 9f, 6f, 15f, 18f, 2f); ln(tint, u, 15f, 18f, 19f, 18f, 2f)
                ln(tint, u, 4f, 18f, 9f, 18f, 2f); ln(tint, u, 9f, 18f, 15f, 6f, 2f); ln(tint, u, 15f, 6f, 19f, 6f, 2f)
                tri(tint, u, 18f, 3f, 18f, 9f, 22f, 6f); tri(tint, u, 18f, 15f, 18f, 21f, 22f, 18f)
            }
            AppIcon.BRIGHTNESS -> {
                drawCircle(tint, 4.5f * u, Offset(12f * u, 12f * u))
                for (i in 0 until 8) {
                    val a = (i * 45.0) * PI / 180.0
                    val c = cos(a).toFloat(); val s = sin(a).toFloat()
                    ln(tint, u, 12f + 7.4f * c, 12f + 7.4f * s, 12f + 10f * c, 12f + 10f * s, 2f)
                }
            }
            AppIcon.VOLUME -> {
                val p = Path().apply {
                    moveTo(3f * u, 9f * u); lineTo(7f * u, 9f * u); lineTo(12f * u, 5f * u)
                    lineTo(12f * u, 19f * u); lineTo(7f * u, 15f * u); lineTo(3f * u, 15f * u); close()
                }
                drawPath(p, tint)
                arcS(tint, u, 9f, 8f, 17f, 16f, -50f, 100f, 2f)
                arcS(tint, u, 7f, 5f, 21f, 19f, -50f, 100f, 2f)
            }
            AppIcon.CLOSE -> { ln(tint, u, 6f, 6f, 18f, 18f, 2.4f); ln(tint, u, 18f, 6f, 6f, 18f, 2.4f) }
        }
    }
}

/** Pill-shaped focusable icon button. [description] is read by screen readers. */
@Composable
fun IconPill(
    icon: AppIcon,
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    dim: Boolean = false,
    label: String? = null,
    focusRequester: FocusRequester? = null,
    size: Dp = 28.dp,
) {
    val accent = LocalAccent.current
    val tint = when {
        selected -> accent
        dim -> Color(0xFF8890A4)
        else -> Color.White
    }
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .semantics { contentDescription = description },
        shape = RoundedCornerShape(50),
        focusedScale = 1.1f,
    ) {
        Row(
            Modifier.padding(horizontal = if (label == null) 16.dp else 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            AppIconView(icon, tint, size = size)
            if (label != null) Text(label, color = tint, fontSize = 13.sp, maxLines = 1)
        }
    }
}
