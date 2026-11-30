package com.aliveplay.tv.ui.components
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells

import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.domain.model.displayTitle
import com.aliveplay.tv.domain.model.meta
import com.aliveplay.tv.ui.theme.LocalAccent

@Composable
fun ScreenBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val accent = LocalAccent.current
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0F1A), Color(0xFF04060C))))) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), center = Offset(300f, 0f), radius = 1300f)
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(listOf(Color(0xFF7B5BFF).copy(alpha = 0.14f), Color.Transparent), center = Offset(1700f, 1000f), radius = 1100f)
            )
        )
        content()
    }
}

/** Focusable, remote-friendly glass surface with animated focus scale and accent border. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    focusedScale: Float = 1.06f,
    content: @Composable BoxScope.(Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) focusedScale else 1f, spring(dampingRatio = 0.75f, stiffness = 500f), label = "focusScale")
    val accent = LocalAccent.current
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 20.dp else 0.dp, shape, ambientColor = accent, spotColor = accent)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (focused) listOf(Color(0x4DFFFFFF), Color(0x1AFFFFFF)) else listOf(Color(0x26FFFFFF), Color(0x0AFFFFFF))
                )
            )
            .border(
                if (focused) 3.dp else 1.dp,
                if (focused) Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f)))
                else Brush.verticalGradient(listOf(Color(0x5CFFFFFF), Color(0x12FFFFFF))),
                shape,
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus?.invoke()
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) { content(focused) }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    fontSize: Int = 16,
) {
    val accent = LocalAccent.current
    FocusSurface(
        onClick = onClick,
        modifier = modifier.then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        onLongClick = onLongClick,
        shape = RoundedCornerShape(50),
        focusedScale = 1.08f,
    ) {
        Text(
            text,
            color = if (selected) accent else Color.White,
            fontSize = fontSize.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
}

@Composable
fun Thumb(uri: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val req = remember(uri) {
        ImageRequest.Builder(ctx).data(Uri.parse(uri)).videoFrameMillis(3000).size(480, 270)
            .memoryCacheKey(uri).diskCacheKey(uri).build()
    }
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF1B2440), Color(0xFF0E1322))))) {
        AsyncImage(model = req, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun VideoCard(
    v: VideoEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocus: (() -> Unit)? = null,
    width: Dp = 260.dp,
) {
    val accent = LocalAccent.current
    FocusSurface(onClick, modifier.width(width), onLongClick, onFocus) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16 / 9f)) {
                Thumb(v.uri, Modifier.fillMaxSize())
                if (v.isFavorite) Text("★", color = Color(0xFFFFD54F), fontSize = 20.sp, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
                if (v.lastPositionMs > 0 && v.durationMs > 0) {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp).background(Color(0x66000000))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((v.lastPositionMs.toFloat() / v.durationMs).coerceIn(0f, 1f)).background(accent))
                    }
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(v.displayTitle(), color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(v.meta(), color = Color(0xFFA0A8BC), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun LoadingSpinner(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val accent = LocalAccent.current
    val t = rememberInfiniteTransition(label = "spin")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle")
    Canvas(modifier.size(size)) {
        val w = 6.dp.toPx()
        drawArc(
            color = accent, startAngle = angle, sweepAngle = 260f, useCenter = false,
            topLeft = Offset(w / 2, w / 2), size = Size(this.size.width - w, this.size.height - w),
            style = Stroke(w, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun TextInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    requester: FocusRequester? = null,
) {
    val accent = LocalAccent.current
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, color = Color(0xFFA0A8BC), fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
            cursorBrush = SolidColor(accent),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x1AFFFFFF))
                .border(if (focused) 3.dp else 1.dp, if (focused) accent else Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun GlassDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF21B2338), Color(0xF20E1322))))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x14FFFFFF))), RoundedCornerShape(24.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    GlassDialog(onDismiss) {
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(message, color = Color(0xFFC8CEDC), fontSize = 16.sp)
        PillButton("OK", onDismiss, focusRequester = fr)
    }
}

/** Pulsing placeholder grid shown while a list is loading (cheap: one alpha animation). */
@Composable
fun LoadingSkeleton(modifier: Modifier = Modifier, count: Int = 8) {
    val t = rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "skeletonAlpha")
    LazyVerticalGrid(
        columns = GridCells.Adaptive(250.dp),
        modifier = modifier,
        userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(12.dp),
    ) {
        items(count) {
            Box(Modifier.fillMaxWidth().aspectRatio(16 / 9f).clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = a * 0.25f)))
        }
    }
}
