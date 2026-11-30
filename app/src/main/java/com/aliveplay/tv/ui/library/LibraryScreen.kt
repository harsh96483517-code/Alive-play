package com.aliveplay.tv.ui.library
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aliveplay.tv.domain.media.NaturalOrder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.domain.model.*
import com.aliveplay.tv.ui.components.*
import com.aliveplay.tv.ui.theme.LocalAccent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(handle: SavedStateHandle, repo: LibraryRepository) : ViewModel() {
    val mode: String = handle.get<String>("mode") ?: "ALL"
    private val folderId: Long = handle.get<Long>("folderId") ?: -1L
    val query = MutableStateFlow("")
    val sortField = MutableStateFlow(SortField.NAME)
    val ascending = MutableStateFlow(true)
    val grid = MutableStateFlow(true)
    val folderName = MutableStateFlow("")

    init {
        if (folderId >= 0) viewModelScope.launch { folderName.value = repo.folderDao.get(folderId)?.displayName.orEmpty() }
    }

    private val source = if (mode == "FOLDER") repo.videoDao.observeByFolder(folderId) else repo.videoDao.observeVisible()

    val videos: StateFlow<List<VideoEntity>?> = combine(source, query, sortField, ascending) { list, q, field, asc ->
        var l = list.filter {
            when (mode) {
                "MOVIES" -> !it.isTvShow() && !it.isAudio()
                "TV" -> it.isTvShow()
                "MUSIC" -> it.isAudio()
                "ALL" -> !it.isAudio()
                "FAVORITES" -> it.isFavorite
                else -> true
            }
        }
        if (q.isNotBlank()) l = l.filter { it.title.contains(q.trim(), ignoreCase = true) }
        val cmp: Comparator<VideoEntity> = when (field) {
            SortField.NAME -> Comparator { a, b -> NaturalOrder.compare(a.title, b.title) }
            SortField.DATE -> compareBy<VideoEntity> { it.modifiedAt }
            SortField.DURATION -> compareBy<VideoEntity> { it.durationMs }
            SortField.SIZE -> compareBy<VideoEntity> { it.sizeBytes }
        }
        l.sortedWith(if (asc) cmp else cmp.reversed())
    }.flowOn(Dispatchers.Default).stateIn<List<VideoEntity>?>(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun cycleSort() { sortField.value = SortField.values()[(sortField.value.ordinal + 1) % SortField.values().size] }
}

@Composable
fun LibraryScreen(onPlay: (Long) -> Unit, vm: LibraryViewModel = hiltViewModel()) {
    val videos by vm.videos.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val sort by vm.sortField.collectAsStateWithLifecycle()
    val asc by vm.ascending.collectAsStateWithLifecycle()
    val grid by vm.grid.collectAsStateWithLifecycle()
    val folderName by vm.folderName.collectAsStateWithLifecycle()
    var actionVideo by remember { mutableStateOf<VideoEntity?>(null) }

    val title = when (vm.mode) {
        "MOVIES" -> "Movies"
        "TV" -> "TV Shows"
        "FAVORITES" -> "Favorites"
        "MUSIC" -> "Music"
        "FOLDER" -> folderName.ifBlank { "Folder" }
        else -> "All Videos"
    }

    ScreenBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("${videos?.size ?: 0} videos", color = Color(0xFFA0A8BC), fontSize = 18.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SearchField(query, { vm.query.value = it }, Modifier.weight(1f))
                PillButton("Sort: ${sort.label}", { vm.cycleSort() })
                PillButton(if (asc) "Asc" else "Desc", { vm.ascending.value = !asc })
                PillButton(if (grid) "Grid" else "List", { vm.grid.value = !grid })
            }
            Spacer(Modifier.height(20.dp))

            val list = videos
            if (list == null) {
                LoadingSkeleton(Modifier.fillMaxSize())
            } else if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (query.isNotBlank()) "No videos match your search" else "No videos here yet", color = Color(0xFFC8CEDC), fontSize = 20.sp)
                }
            } else if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(250.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    items(list, key = { it.id }) { v ->
                        VideoCard(v, onClick = { onPlay(v.id) }, onLongClick = { actionVideo = v }, width = 250.dp)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(12.dp)) {
                    items(list, key = { it.id }) { v -> VideoListRow(v, { onPlay(v.id) }, { actionVideo = v }) }
                }
            }
        }
    }
    actionVideo?.let { v -> VideoActionDialog(v, onPlay = { onPlay(v.id) }, onDismiss = { actionVideo = null }) }
}

@Composable
private fun VideoListRow(v: VideoEntity, onClick: () -> Unit, onLong: () -> Unit) {
    FocusSurface(onClick, Modifier.fillMaxWidth(), onLong, focusedScale = 1.02f, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(start = 14.dp, end = 28.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Thumb(v.uri, Modifier.width(160.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f)) {
                Text(v.displayTitle(), color = Color.White, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(v.meta(), color = Color(0xFFA0A8BC), fontSize = 14.sp)
            }
            if (v.isFavorite) Text("★", color = Color(0xFFFFD54F), fontSize = 22.sp)
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
        cursorBrush = SolidColor(accent),
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(50))
            .background(Color(0x1AFFFFFF))
            .border(if (focused) 3.dp else 1.dp, if (focused) accent else Color(0x33FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 20.dp, vertical = 11.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text("Search…", color = Color(0xFF8890A4), fontSize = 16.sp)
                inner()
            }
        },
    )
}
