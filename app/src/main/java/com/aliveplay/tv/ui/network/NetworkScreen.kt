package com.aliveplay.tv.ui.network
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aliveplay.tv.data.net.NetClient
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.activity.compose.BackHandler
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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import com.aliveplay.tv.data.db.NetworkConnectionEntity
import com.aliveplay.tv.data.net.DavEntry
import com.aliveplay.tv.data.net.WebDav
import com.aliveplay.tv.data.prefs.SettingsRepository
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.domain.model.fmtSize
import com.aliveplay.tv.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NetworkViewModel @Inject constructor(
    private val repo: LibraryRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    val connections: StateFlow<List<NetworkConnectionEntity>> =
        repo.connections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(name: String, protocol: String, url: String, user: String, pass: String) {
        viewModelScope.launch { repo.addConnection(name, protocol, url, user, pass) }
    }
    fun delete(c: NetworkConnectionEntity) = repo.deleteConnection(c)

    fun test(c: NetworkConnectionEntity, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val headers = repo.authHeaders(c.id)
            val timeout = settingsRepo.settings.first().networkTimeoutSec
            NetClient.probe(c.url, headers, timeout).fold(
                onSuccess = { onResult(it) },
                onFailure = { com.aliveplay.tv.util.AppLog.e("Network", "test failed: ${it.message}"); onResult("Failed: ${it.message}") },
            )
        }
    }
}

@Composable
fun NetworkScreen(
    onBrowse: (Long) -> Unit,
    onPlayUrl: (url: String, title: String, connId: Long) -> Unit,
    vm: NetworkViewModel = hiltViewModel(),
) {
    val list by vm.connections.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showUrl by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<NetworkConnectionEntity?>(null) }

    ScreenBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Network", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                PillButton("Play URL", { showUrl = true })
                PillButton("Add connection", { showAdd = true })
            }
            Text(
                "Supported: direct HTTP/HTTPS video links and WebDAV servers (with username and password). FTP and SMB shares are not supported in this build.",
                color = Color(0xFFA0A8BC), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(20.dp))
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No saved connections", color = Color(0xFFC8CEDC), fontSize = 20.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(8.dp)) {
                    items(list, key = { it.id }) { c ->
                        FocusSurface(
                            onClick = { if (c.protocol == "WEBDAV") onBrowse(c.id) else onPlayUrl(c.url, c.name, c.id) },
                            modifier = Modifier.fillMaxWidth(),
                            onLongClick = { toDelete = c },
                            focusedScale = 1.02f, shape = RoundedCornerShape(50),
                        ) {
                            Column(Modifier.padding(horizontal = 32.dp, vertical = 16.dp)) {
                                Text("${c.name}  •  ${if (c.protocol == "WEBDAV") "WebDAV" else "Direct URL"}${if (c.url.startsWith("http://", true)) "  •  not encrypted" else ""}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Text(c.url, color = Color(0xFFA0A8BC), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Text("Tip: hold OK on a connection to delete it.", color = Color(0xFF8890A4), fontSize = 13.sp)
            }
        }
    }

    if (showAdd) AddConnectionDialog(onDismiss = { showAdd = false }, onSave = { n, p, u, us, pw -> vm.add(n, p, u, us, pw); showAdd = false })
    if (showUrl) PlayUrlDialog(onDismiss = { showUrl = false }, onPlay = { showUrl = false; onPlayUrl(it, it.substringAfterLast('/').ifBlank { "Stream" }, -1L) })
    toDelete?.let { c ->
        val fr = remember { FocusRequester() }
        var testMsg by remember(c.id) { mutableStateOf<String?>(null) }
        var testing by remember(c.id) { mutableStateOf(false) }
        LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
        GlassDialog({ toDelete = null }) {
            Text(c.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            testMsg?.let { Text(it, color = Color(0xFFC8CEDC), fontSize = 15.sp, modifier = Modifier.width(420.dp)) }
            PillButton(if (testing) "Testing…" else "Test connection", {
                if (!testing) { testing = true; vm.test(c) { testMsg = it; testing = false } }
            }, focusRequester = fr)
            PillButton("Delete", { vm.delete(c); toDelete = null })
            PillButton("Close", { toDelete = null })
        }
    }
}

private fun validUrl(u: String) = u.startsWith("http://", true) || u.startsWith("https://", true)

@Composable
private fun PlayUrlDialog(onDismiss: () -> Unit, onPlay: (String) -> Unit) {
    var url by remember { mutableStateOf("https://") }
    var err by remember { mutableStateOf<String?>(null) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    GlassDialog(onDismiss) {
        Text("Play a video URL", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        TextInput("Direct http:// or https:// link", url, { url = it }, Modifier.width(520.dp), requester = fr)
        err?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 14.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Play", { if (validUrl(url.trim())) onPlay(url.trim()) else err = "Enter a valid http:// or https:// address" })
            PillButton("Cancel", onDismiss)
        }
    }
}

@Composable
private fun AddConnectionDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf("WEBDAV") }
    var url by remember { mutableStateOf("https://") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    GlassDialog(onDismiss) {
        Text("Add connection", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("WebDAV (browse)", { protocol = "WEBDAV" }, selected = protocol == "WEBDAV")
            PillButton("Direct URL", { protocol = "HTTP" }, selected = protocol == "HTTP")
        }
        TextInput("Name", name, { name = it }, Modifier.width(520.dp), requester = fr)
        TextInput(if (protocol == "WEBDAV") "WebDAV folder address (https://host/path/)" else "Video file address", url, { url = it }, Modifier.width(520.dp))
        TextInput("Username (optional)", user, { user = it }, Modifier.width(520.dp))
        TextInput("Password (stored encrypted)", pass, { pass = it }, Modifier.width(520.dp), password = true)
        if (url.trim().startsWith("http://", true)) {
            Text("Not encrypted: password and video travel in plain text on the network. Use https:// when you can.", color = Color(0xFFFFD54F), fontSize = 13.sp, modifier = Modifier.width(520.dp))
        }
        err?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 14.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Save", {
                val u = url.trim()
                when {
                    name.isBlank() -> err = "Enter a name"
                    !validUrl(u) -> err = "Enter a valid http:// or https:// address"
                    else -> onSave(name.trim(), protocol, if (protocol == "WEBDAV" && !u.endsWith("/")) "$u/" else u, user.trim(), pass)
                }
            })
            PillButton("Cancel", onDismiss)
        }
    }
}

// ------------------------------------------------------------------ WebDAV browser

@HiltViewModel
class NetworkBrowseViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val repo: LibraryRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    val connId: Long = handle.get<Long>("connId") ?: -1L
    val entries = MutableStateFlow<List<DavEntry>>(emptyList())
    val loading = MutableStateFlow(true)
    val error = MutableStateFlow<String?>(null)
    val title = MutableStateFlow("")

    private val stack = ArrayDeque<String>()
    private var headers: Map<String, String> = emptyMap()
    private var timeout = 15
    private var lastRequested: String? = null

    init {
        viewModelScope.launch {
            val c = repo.networkDao.get(connId)
            if (c == null) { loading.value = false; error.value = "Connection not found"; return@launch }
            title.value = c.name
            headers = repo.authHeaders(connId)
            timeout = settingsRepo.settings.first().networkTimeoutSec
            open(c.url)
        }
    }

    fun open(url: String) {
        lastRequested = url
        viewModelScope.launch {
            loading.value = true; error.value = null
            WebDav.list(url, headers, timeout)
                .onSuccess { list -> entries.value = list.filter { it.isDir || WebDav.isVideo(it.name) }; stack.addLast(url) }
                .onFailure { error.value = it.message ?: "Network error" }
            loading.value = false
        }
    }

    fun retry() { lastRequested?.let { open(it) } }

    /** Returns true if it navigated up inside the share. */
    fun up(): Boolean {
        if (stack.size <= 1) return false
        stack.removeLast()
        open(stack.removeLast())
        return true
    }
}

@Composable
fun NetworkBrowseScreen(
    onBack: () -> Unit,
    onPlayUrl: (url: String, title: String, connId: Long) -> Unit,
    vm: NetworkBrowseViewModel = hiltViewModel(),
) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val title by vm.title.collectAsStateWithLifecycle()
    BackHandler { if (!vm.up()) onBack() }

    ScreenBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            Text(title.ifBlank { "WebDAV" }, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingSpinner() }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val fr = remember { FocusRequester() }
                    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(error ?: "", color = Color(0xFFFF8A80), fontSize = 18.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PillButton("Retry", { vm.retry() }, focusRequester = fr)
                            PillButton("Back", onBack)
                        }
                    }
                }
                entries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No folders or videos here", color = Color(0xFFC8CEDC), fontSize = 20.sp)
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(8.dp)) {
                    items(entries, key = { it.url }) { e ->
                        FocusSurface(
                            onClick = { if (e.isDir) vm.open(e.url) else onPlayUrl(e.url, e.name, vm.connId) },
                            modifier = Modifier.fillMaxWidth(),
                            focusedScale = 1.02f, shape = RoundedCornerShape(50),
                        ) {
                            Row(Modifier.padding(horizontal = 32.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (e.isDir) "Folder" else "Video", color = Color(0xFFA0A8BC), fontSize = 13.sp, modifier = Modifier.width(64.dp))
                                Text(e.name, color = Color.White, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (!e.isDir) Text(fmtSize(e.size), color = Color(0xFFA0A8BC), fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
