package com.aliveplay.tv.ui.folders
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aliveplay.tv.data.repo.MediaStoreScanner
import androidx.compose.foundation.shape.RoundedCornerShape

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import com.aliveplay.tv.data.db.FolderEntity
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FoldersViewModel @Inject constructor(private val repo: LibraryRepository) : ViewModel() {
    val folders: StateFlow<List<FolderEntity>> =
        repo.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val status: StateFlow<String?> = repo.status
    val message = MutableStateFlow<String?>(null)

    fun add(uri: Uri) { viewModelScope.launch { message.value = repo.addFolder(uri) } }
    fun hasPermission() = repo.hasMediaPermission()
    fun scanDevice() = repo.syncDeviceAsync()
    fun rescan(f: FolderEntity) = repo.rescanAsync(f)
    fun setHidden(f: FolderEntity, h: Boolean) = repo.setHidden(f, h)
    fun remove(f: FolderEntity) = repo.removeFolder(f)
}

@Composable
fun FoldersScreen(onBrowse: (Long) -> Unit, vm: FoldersViewModel = hiltViewModel()) {
    val folders by vm.folders.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<FolderEntity?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.add(uri)
    }
    val launchPicker = {
        try { picker.launch(null) } catch (e: ActivityNotFoundException) {
            localError = "This device has no file picker. Install a file manager app that supports folder selection, or use a USB/SD card with a file manager."
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.scanDevice() else localError = "Video access was denied. Allow it in Android settings to find videos automatically."
    }

    ScreenBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Folders", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton("Scan device", { if (vm.hasPermission()) vm.scanDevice() else permLauncher.launch(MediaStoreScanner.permission()) })
                    PillButton("Add folder", { launchPicker() })
                }
            }
            Text(
                "Videos on this device (internal storage, USB, SD card) are found automatically once you allow video access. You can also add one folder by hand for subtitle detection.",
                color = Color(0xFFA0A8BC), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp),
            )
            status?.let { Text(it, color = Color(0xFFFFD54F), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(20.dp))
            if (folders.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No folders added yet", color = Color(0xFFC8CEDC), fontSize = 20.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(8.dp)) {
                    items(folders, key = { it.id }) { f ->
                        FocusSurface({ selected = f }, Modifier.fillMaxWidth(), onLongClick = { selected = f }, focusedScale = 1.02f, shape = RoundedCornerShape(50)) {
                            Column(Modifier.padding(horizontal = 32.dp, vertical = 16.dp)) {
                                Text(f.displayName + if (f.hidden) "  (hidden)" else "", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Text(Uri.decode(f.treeUri.removePrefix(MediaStoreScanner.PREFIX)), color = Color(0xFFA0A8BC), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { f ->
        val fr = remember { FocusRequester() }
        LaunchedEffect(f.id) { runCatching { fr.requestFocus() } }
        GlassDialog({ selected = null }) {
            Text(f.displayName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            PillButton("Browse videos", { selected = null; onBrowse(f.id) }, focusRequester = fr)
            PillButton("Rescan", { vm.rescan(f); selected = null })
            PillButton(if (f.hidden) "Show in library" else "Hide from library", { vm.setHidden(f, !f.hidden); selected = null })
            if (!MediaStoreScanner.isDeviceFolder(f)) PillButton("Remove folder", { vm.remove(f); selected = null })
            PillButton("Cancel", { selected = null })
        }
    }
    message?.let { MessageDialog("Folder", it) { vm.message.value = null } }
    localError?.let { MessageDialog("Cannot open picker", it) { localError = null } }
}
