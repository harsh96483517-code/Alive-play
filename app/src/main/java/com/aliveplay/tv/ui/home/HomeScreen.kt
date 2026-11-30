package com.aliveplay.tv.ui.home
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aliveplay.tv.data.repo.MediaStoreScanner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    val cont by vm.continueWatching.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    val hasFolders by vm.hasFolders.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    // Blur is skipped on low-RAM / old devices to keep scrolling smooth.
    val canBlur = remember { Build.VERSION.SDK_INT >= 31 && !(ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice }

    var focused by remember { mutableStateOf<VideoEntity?>(null) }
    var actionVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val updateInfo by vm.updateInfo.collectAsStateWithLifecycle()
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.scanDevice() }
    // Ask once for video access so every folder with videos shows up automatically.
    LaunchedEffect(Unit) {
        if (!vm.askedPermission && !vm.hasPermission()) {
            vm.askedPermission = true
            runCatching { permLauncher.launch(MediaStoreScanner.permission()) }
        }
    }

    ScreenBackground {
        focused?.let { f ->
            Crossfade(targetState = f.uri, animationSpec = tween(500), label = "backdrop") { uri ->
                Thumb(uri, Modifier.fillMaxSize().alpha(0.32f).then(if (canBlur) Modifier.blur(28.dp) else Modifier))
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xCC0B0F1A), Color(0xF004060C)))))

        Row(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
            AnimatedVisibility(visible, enter = fadeIn(tween(500)) + slideInHorizontally(tween(500)) { -it / 2 }) {
                SideNav(onNavigate)
            }
            Spacer(Modifier.width(28.dp))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                status?.let { Text(it, color = Color(0xFFFFD54F), fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }

                if (!hasFolders && all.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Welcome to Alive Play", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                            Text("Allow video access to find all your videos automatically, or add a folder yourself.", color = Color(0xFFC8CEDC), fontSize = 17.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                PillButton("Find my videos", { if (vm.hasPermission()) vm.scanDevice() else permLauncher.launch(MediaStoreScanner.permission()) }, fontSize = 20)
                                PillButton("Add a folder", { onNavigate(Routes.FOLDERS) }, fontSize = 20)
                            }
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(24.dp), contentPadding = PaddingValues(bottom = 40.dp)) {
                        if (cont.isNotEmpty()) item { VideoRow("Continue Watching", cont, 0, visible, { focused = it }, onPlay) { actionVideo = it } }
                        if (recent.isNotEmpty()) item { VideoRow("Recently Played", recent, 1, visible, { focused = it }, onPlay) { actionVideo = it } }
                        if (recentlyAdded.isNotEmpty()) item { VideoRow("Recently Added", recentlyAdded, 2, visible, { focused = it }, onPlay) { actionVideo = it } }
                        if (favorites.isNotEmpty()) item { VideoRow("Favorites", favorites, 3, visible, { focused = it }, onPlay) { actionVideo = it } }
                        if (all.isNotEmpty()) item {
                            VideoRow("All Videos", all, 2, visible, { focused = it }, onPlay, seeAll = if (total > all.size) ({ onNavigate(Routes.library("ALL")) }) else null) { actionVideo = it }
                        } else if (hasFolders) item {
                            Text("No videos found yet. If a scan is running, they will appear shortly.", color = Color(0xFFC8CEDC), fontSize = 18.sp)
                        }
                    }
                }
            }
        }
    }

    actionVideo?.let { v -> VideoActionDialog(v, onPlay = { onPlay(v.id) }, onDismiss = { actionVideo = null }) }
    updateInfo?.let { UpdateDialog(it) { vm.updateInfo.value = null } }
}

@Composable
private fun SideNav(onNavigate: (String) -> Unit) {
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(28.dp)
    val items = listOf(
        "All Videos" to Routes.library("ALL"),
        "Movies" to Routes.library("MOVIES"),
        "TV Shows" to Routes.library("TV"),
        "Music" to Routes.library("MUSIC"),
        "Favorites" to Routes.library("FAVORITES"),
        "Folders" to Routes.FOLDERS,
        "Network" to Routes.NETWORK,
        "Settings" to Routes.SETTINGS,
    )
    Column(
        Modifier.fillMaxHeight().width(230.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0DFFFFFF))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x12FFFFFF))), shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("ALIVE PLAY", color = accent, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, modifier = Modifier.padding(start = 6.dp, bottom = 14.dp))
        items.forEach { (label, route) -> PillButton(label, { onNavigate(route) }, Modifier.fillMaxWidth()) }
    }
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
