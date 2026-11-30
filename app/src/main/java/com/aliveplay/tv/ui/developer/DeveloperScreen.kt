package com.aliveplay.tv.ui.developer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import com.aliveplay.tv.BuildConfig
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.ui.components.*
import com.aliveplay.tv.ui.theme.LocalAccent
import com.aliveplay.tv.util.AppLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Edit these values to put your own details on the Developer screen. */
object DeveloperInfo {
    const val NAME = "Alive Play Developer"
    const val ROLE = "Android developer"
    const val BIO = "I build Android apps. Alive Play is a TV video player made with Kotlin, Jetpack Compose and Media3."
    /** Label to URL, for example "GitHub" to "https://github.com/yourname". Leave empty to hide. */
    val LINKS: List<Pair<String, String>> = emptyList()
}

data class LibraryStats(val videos: Int = 0, val favorites: Int = 0, val folders: Int = 0)

@HiltViewModel
class DeveloperViewModel @Inject constructor(private val repo: LibraryRepository) : ViewModel() {
    val stats = MutableStateFlow(LibraryStats())
    val scanStatus = repo.status

    init {
        viewModelScope.launch {
            stats.value = withContext(Dispatchers.IO) {
                LibraryStats(repo.videoDao.count(), repo.videoDao.countFavorites(), repo.folderDao.getAll().size)
            }
        }
    }
}

@Composable
fun DeveloperScreen(onCodecs: () -> Unit, vm: DeveloperViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    var linkError by remember { mutableStateOf<String?>(null) }
    val stats by vm.stats.collectAsStateWithLifecycle()
    val scanStatus by vm.scanStatus.collectAsStateWithLifecycle()
    val logVersion by AppLog.version.collectAsStateWithLifecycle()
    val log = remember(logVersion) { AppLog.snapshot().take(60) }

    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    val dm = ctx.resources.displayMetrics
    val device = listOf(
        "App" to "Alive Play ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})",
        "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "RAM" to "${mem.totalMem / 1048576} MB total, ${am.memoryClass} MB per app",
        "Low-RAM mode" to if (am.isLowRamDevice) "Yes (smaller buffers, no blur)" else "No",
        "Screen" to "${dm.widthPixels}x${dm.heightPixels} @ ${dm.densityDpi} dpi",
    )
    val library = listOf(
        "Videos indexed" to "${stats.videos}",
        "Favorites" to "${stats.favorites}",
        "Folders" to "${stats.folders}",
        "Scan status" to (scanStatus ?: "Idle"),
    )

    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 48.dp),
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("Developer", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
            item {
                FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(36.dp)) {
                    Column(Modifier.padding(horizontal = 32.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(DeveloperInfo.NAME, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text(DeveloperInfo.ROLE, color = Color(0xFFA0A8BC), fontSize = 16.sp)
                        Text(DeveloperInfo.BIO, color = Color.White, fontSize = 17.sp)
                    }
                }
            }
            items(DeveloperInfo.LINKS) { (label, url) ->
                PillButton(label, {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    catch (e: Exception) { linkError = url }
                })
            }
            linkError?.let { u -> item { Text("No browser found. Link: $u", color = Color(0xFFFFD54F), fontSize = 14.sp) } }

            item { Header("DEVICE INFO") }
            items(device) { (k, v) -> Row2(k, v) }
            item { Header("LIBRARY STATISTICS") }
            items(library) { (k, v) -> Row2(k, v) }

            item { PillButton("Codec diagnostics", onCodecs) }

            item { Header("DEBUG LOG (sensitive data removed)") }
            if (log.isEmpty()) item { Text("Nothing logged yet.", color = Color(0xFFA0A8BC), fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp)) }
            else {
                item { PillButton("Clear log", { AppLog.clear() }) }
                items(log) { line ->
                    FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.01f, shape = RoundedCornerShape(24.dp)) {
                        Text(line, color = if (line.contains(" E/")) Color(0xFFFFB4AB) else Color(0xFFC8CEDC), fontSize = 13.sp, maxLines = 2, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(text, color = LocalAccent.current, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 14.dp, start = 8.dp))
}

@Composable
private fun Row2(k: String, v: String) {
    FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 32.dp, vertical = 14.dp)) {
            Text(k, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Text(v, color = Color(0xFFA0A8BC), fontSize = 16.sp)
        }
    }
}
