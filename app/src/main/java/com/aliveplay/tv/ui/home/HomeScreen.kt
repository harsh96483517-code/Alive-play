package com.aliveplay.tv.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Text
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.ui.components.*
import com.aliveplay.tv.ui.navigation.Routes
import com.aliveplay.tv.ui.theme.LocalAccent

@Composable
fun HomeScreen(onNavigate: (String) -> Unit, onPlay: (Long) -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val cont by vm.continueWatching.collectAsState()
    val recent by vm.recent.collectAsState()
    val all by vm.all.collectAsState()
    val total by vm.total.collectAsState()
    val hasFolders by vm.hasFolders.collectAsState()
    val status by vm.status.collectAsState()
    val accent = LocalAccent.current

    var focused by remember { mutableStateOf<VideoEntity?>(null) }
    var actionVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    ScreenBackground {
        focused?.let { f ->
            Crossfade(targetState = f.uri, animationSpec = tween(500), label = "backdrop") { uri ->
                Thumb(uri, Modifier.fillMaxSize().alpha(0.35f).blur(28.dp))
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xCC0B0F1A), Color(0xF004060C)))))

        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            AnimatedVisibility(visible, enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { -it / 2 }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ALIVE PLAY", color = accent, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("Movies", { onNavigate(Routes.library("MOVIES")) })
                        PillButton("TV Shows", { onNavigate(Routes.library("TV")) })
                        PillButton("Folders", { onNavigate(Routes.FOLDERS) })
                        PillButton("Favorites", { onNavigate(Routes.library("FAVORITES")) })
                        PillButton("Network", { onNavigate(Routes.NETWORK) })
                        PillButton("Settings", { onNavigate(Routes.SETTINGS) })
                    }
                }
            }
            status?.let { Text(it, color = Color(0xFFFFD54F), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(20.dp))

            if (!hasFolders && all.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Welcome to Alive Play", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Text("Add a folder from internal storage, USB drive or SD card to build your library.", color = Color(0xFFC8CEDC), fontSize = 18.sp)
                        PillButton("Add a folder", { onNavigate(Routes.FOLDERS) }, fontSize = 20)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(28.dp), contentPadding = PaddingValues(bottom = 40.dp)) {
                    if (cont.isNotEmpty()) item { VideoRow("Continue Watching", cont, 0, visible, { focused = it }, onPlay) { actionVideo = it } }
                    if (recent.isNotEmpty()) item { VideoRow("Recently Played", recent, 1, visible, { focused = it }, onPlay) { actionVideo = it } }
                    if (all.isNotEmpty()) item {
                        VideoRow("All Videos", all, 2, visible, { focused = it }, onPlay, seeAll = if (total > all.size) ({ onNavigate(Routes.library("ALL")) }) else null) { actionVideo = it }
                    } else if (hasFolders) item {
                        Text("No videos found yet. If a scan is running, they will appear shortly.", color = Color(0xFFC8CEDC), fontSize = 18.sp)
                    }
                }
            }
        }
    }

    actionVideo?.let { v -> VideoActionDialog(v, onPlay = { onPlay(v.id) }, onDismiss = { actionVideo = null }) }
}

@Composable
private fun VideoRow(
    title: String,
    videos: List<VideoEntity>,
    index: Int,
    visible: Boolean,
    onFocus: (VideoEntity) -> Unit,
    onPlay: (Long) -> Unit,
    seeAll: (() -> Unit)? = null,
    onLong: (VideoEntity) -> Unit,
) {
    val delay = 150 + index * 120
    AnimatedVisibility(visible, enter = fadeIn(tween(600, delay)) + slideInVertically(tween(600, delay)) { it / 5 }) {
        Column {
            SectionTitle(title)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp), contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp)) {
                items(videos, key = { it.id }) { v ->
                    VideoCard(v, onClick = { onPlay(v.id) }, onLongClick = { onLong(v) }, onFocus = { onFocus(v) })
                }
                if (seeAll != null) item {
                    FocusSurface(seeAll, Modifier.width(180.dp).aspectRatio(16 / 9f)) {
                        Text("See all", color = Color.White, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
        }
    }
}
