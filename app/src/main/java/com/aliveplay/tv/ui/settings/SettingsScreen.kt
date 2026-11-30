package com.aliveplay.tv.ui.settings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aliveplay.tv.data.repo.MediaStoreScanner
import com.aliveplay.tv.data.net.UpdateInfo
import com.aliveplay.tv.data.net.UpdateChecker
import androidx.compose.ui.focus.FocusRequester
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.shape.RoundedCornerShape

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import coil.imageLoader
import com.aliveplay.tv.BuildConfig
import com.aliveplay.tv.data.prefs.SettingsRepository
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.domain.model.*
import com.aliveplay.tv.ui.components.*
import com.aliveplay.tv.ui.theme.LocalAccent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val info: UpdateInfo) : UpdateUi
    data class Error(val msg: String) : UpdateUi
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val repo: LibraryRepository,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val videoCount = MutableStateFlow(0)
    val cacheBytes = MutableStateFlow(0L)

    init { refreshStorage() }

    fun update(t: (AppSettings) -> AppSettings) { viewModelScope.launch { settingsRepo.update(t) } }

    fun refreshStorage() {
        viewModelScope.launch {
            videoCount.value = withContext(Dispatchers.IO) { repo.videoDao.count() }
            cacheBytes.value = withContext(Dispatchers.IO) { ctx.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                ctx.imageLoader.memoryCache?.clear()
                ctx.imageLoader.diskCache?.clear()
            }
            refreshStorage()
        }
    }

    fun clearHistory() = repo.clearHistory()
    fun rescan() = repo.rescanAllAsync(force = true)
    fun hasPermission() = repo.hasMediaPermission()
    fun scanDevice() = repo.syncDeviceAsync()

    val updateState = MutableStateFlow<UpdateUi>(UpdateUi.Idle)

    fun checkUpdate() {
        val name = settings.value.updateRepo
        if (name.isBlank()) { updateState.value = UpdateUi.Error("Set your GitHub repository first (owner/repo)."); return }
        viewModelScope.launch {
            updateState.value = UpdateUi.Checking
            UpdateChecker.check(name, BuildConfig.VERSION_NAME).fold(
                onSuccess = { updateState.value = if (it == null) UpdateUi.UpToDate else UpdateUi.Available(it) },
                onFailure = { updateState.value = UpdateUi.Error(it.message ?: "Update check failed") },
            )
        }
    }
}

private fun <T> cycle(list: List<T>, cur: T): T = list[(list.indexOf(cur) + 1) % list.size]

@Composable
fun SettingsScreen(onCodecs: () -> Unit, onNetwork: () -> Unit, onDeveloper: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val videoCount by vm.videoCount.collectAsStateWithLifecycle()
    val cacheBytes by vm.cacheBytes.collectAsStateWithLifecycle()
    val accent = LocalAccent.current
    var notice by remember { mutableStateOf<String?>(null) }
    var showRepo by remember { mutableStateOf(false) }
    val ui by vm.updateState.collectAsStateWithLifecycle()
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { vm.scanDevice(); notice = "Scanning device videos in the background." }
        else notice = "Video access was denied. Allow it in Android settings to find videos automatically."
    }

    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 48.dp),
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("Settings", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold) }

            item { Header("Player") }
            item { Row2("Skip duration", "${s.skipSeconds} seconds") { vm.update { it.copy(skipSeconds = cycle(Presets.skipValues, it.skipSeconds)) } } }
            item { Row2("Default aspect", s.aspectMode.label) { vm.update { it.copy(aspectMode = cycle(AspectMode.values().toList(), it.aspectMode)) } } }
            item { Row2("Skip silence in audio", if (s.skipSilence) "On" else "Off") { vm.update { it.copy(skipSilence = !it.skipSilence) } } }

            item { Header("Playback") }
            item { Row2("Resume playback", if (s.resumePlayback) "On" else "Off") { vm.update { it.copy(resumePlayback = !it.resumePlayback) } } }
            item { Row2("Auto-play next video", if (s.autoPlayNext) "On" else "Off") { vm.update { it.copy(autoPlayNext = !it.autoPlayNext) } } }
            item { Row2("Repeat mode", s.repeatMode.label) { vm.update { it.copy(repeatMode = cycle(RepeatPlayMode.values().toList(), it.repeatMode)) } } }
            item { Row2("Default speed", "${s.defaultSpeed}x") { vm.update { it.copy(defaultSpeed = cycle(Presets.speeds, it.defaultSpeed)) } } }

            item { Header("Decoder") }
            item { Row2("Decoder preference", if (s.preferHardwareDecoding) "Hardware first" else "Software first") { vm.update { it.copy(preferHardwareDecoding = !it.preferHardwareDecoding) } } }
            item { Row2("Fall back to another decoder if one fails", if (s.decoderFallback) "On" else "Off") { vm.update { it.copy(decoderFallback = !it.decoderFallback) } } }
            item { Row2("Codec report", "What this device can decode") { onCodecs() } }

            item { Header("Subtitles") }
            item { Row2("Size", "${s.subtitleSizeSp} sp") { vm.update { it.copy(subtitleSizeSp = cycle(Presets.subtitleSizes, it.subtitleSizeSp)) } } }
            item {
                val cur = Presets.subtitleColors.firstOrNull { it.second == s.subtitleColor }?.first ?: "Custom"
                Row2("Color", cur) { vm.update { st -> st.copy(subtitleColor = cycle(Presets.subtitleColors.map { it.second }, st.subtitleColor)) } }
            }
            item {
                val cur = Presets.subtitleBackgrounds.firstOrNull { it.second == s.subtitleBackground }?.first ?: "Custom"
                Row2("Background", cur) { vm.update { st -> st.copy(subtitleBackground = cycle(Presets.subtitleBackgrounds.map { it.second }, st.subtitleBackground)) } }
            }
            item {
                val cur = Presets.subtitlePositions.firstOrNull { it.second == s.subtitlePosition }?.first ?: "Custom"
                Row2("Position", cur) { vm.update { st -> st.copy(subtitlePosition = cycle(Presets.subtitlePositions.map { it.second }, st.subtitlePosition)) } }
            }
            item { Row2("Outline", if (s.subtitleOutline) "On" else "Off") { vm.update { it.copy(subtitleOutline = !it.subtitleOutline) } } }
            item { Row2("Default delay", "+${s.subtitleDelayMs / 1000.0}s") { vm.update { it.copy(subtitleDelayMs = cycle(Presets.delays, it.subtitleDelayMs)) } } }
            item {
                val cur = Presets.languages.firstOrNull { it.first == s.preferredSubtitleLang }?.second ?: s.preferredSubtitleLang
                Row2("Preferred language", cur) { vm.update { st -> st.copy(preferredSubtitleLang = cycle(Presets.languages.map { it.first }, st.preferredSubtitleLang)) } }
            }

            item { Header("Audio") }
            item {
                val cur = Presets.languages.firstOrNull { it.first == s.preferredAudioLang }?.second ?: s.preferredAudioLang
                Row2("Preferred language", cur) { vm.update { st -> st.copy(preferredAudioLang = cycle(Presets.languages.map { it.first }, st.preferredAudioLang)) } }
            }

            item { Header("Network") }
            item { Row2("Connection timeout", "${s.networkTimeoutSec} seconds") { vm.update { it.copy(networkTimeoutSec = cycle(Presets.timeouts, it.networkTimeoutSec)) } } }
            item { Row2("Saved connections", "Manage WebDAV / URL connections") { onNetwork() } }

            item { Header("Theme") }
            item {
                val cur = Presets.accents.firstOrNull { it.second == s.accentColor }?.first ?: "Custom"
                Row2("Accent color", cur) { vm.update { st -> st.copy(accentColor = cycle(Presets.accents.map { it.second }, st.accentColor)) } }
            }

            item { Header("Storage") }
            item { Row2("Library", "$videoCount videos indexed") { vm.rescan(); notice = "Rescanning your folders in the background." } }
            item {
                Row2("Scan device for videos", "Find all videos automatically") {
                    if (vm.hasPermission()) { vm.scanDevice(); notice = "Scanning device videos in the background." }
                    else permLauncher.launch(MediaStoreScanner.permission())
                }
            }
            item { Row2("Clear thumbnail cache", fmtSize(cacheBytes).ifBlank { "Empty" }) { vm.clearCache(); notice = "Cache cleared." } }
            item { Row2("Clear watch history", "Removes Continue Watching and Recently Played") { vm.clearHistory(); notice = "Watch history cleared." } }

            item { Header("Updates") }
            item { Row2("Check for updates", if (ui is UpdateUi.Checking) "Checking…" else "Installed: v${BuildConfig.VERSION_NAME}") { vm.checkUpdate() } }
            item { Row2("GitHub repository", s.updateRepo.ifBlank { "Not set (owner/repo)" }) { showRepo = true } }
            item { Row2("Check automatically on start", if (s.autoUpdateCheck) "On" else "Off") { vm.update { it.copy(autoUpdateCheck = !it.autoUpdateCheck) } } }

            item { Header("Developer") }
            item { Row2("About the developer", "Info and device details") { onDeveloper() } }

            item { Header("About") }
            item {
                Column(Modifier.padding(start = 8.dp)) {
                    Text("Alive Play ${BuildConfig.VERSION_NAME}", color = accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Playback engine: AndroidX Media3 ExoPlayer. Formats depend on this device's decoders; see Codec report.", color = Color(0xFFA0A8BC), fontSize = 14.sp)
                }
            }
        }
    }
    notice?.let { MessageDialog("Alive Play", it) { notice = null; vm.refreshStorage() } }

    when (val u = ui) {
        is UpdateUi.Available -> UpdateDialog(u.info) { vm.updateState.value = UpdateUi.Idle }
        is UpdateUi.UpToDate -> MessageDialog("Up to date", "You already have the latest version (${BuildConfig.VERSION_NAME}).") { vm.updateState.value = UpdateUi.Idle }
        is UpdateUi.Error -> MessageDialog("Update check", u.msg) { vm.updateState.value = UpdateUi.Idle }
        else -> {}
    }
    if (showRepo) RepoDialog(s.updateRepo, onDismiss = { showRepo = false }, onSave = { r -> vm.update { it.copy(updateRepo = r) }; showRepo = false })
}

@Composable
private fun RepoDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(current) }
    var err by remember { mutableStateOf<String?>(null) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    GlassDialog(onDismiss) {
        Text("GitHub repository", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Where new versions are published as GitHub Releases.", color = Color(0xFFA0A8BC), fontSize = 14.sp)
        TextInput("owner/repo (example: myname/AlivePlay)", value, { value = it }, Modifier.width(520.dp), requester = fr)
        err?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 14.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Save", { if (value.isBlank() || UpdateChecker.isValidRepo(value)) onSave(value.trim()) else err = "Use the form owner/repo" })
            PillButton("Cancel", onDismiss)
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(text.uppercase(), color = LocalAccent.current, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 18.dp, start = 8.dp))
}

@Composable
private fun Row2(title: String, value: String, onClick: () -> Unit) {
    FocusSurface(onClick, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 32.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Text(value, color = Color(0xFFA0A8BC), fontSize = 16.sp)
        }
    }
}
