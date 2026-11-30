package com.aliveplay.tv.ui.player
import com.aliveplay.tv.domain.model.RepeatPlayMode

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.data.prefs.SettingsRepository
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.domain.model.AppSettings
import com.aliveplay.tv.domain.model.PlayItem
import com.aliveplay.tv.domain.model.SubFile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    private val repo: LibraryRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    suspend fun resolve(): PlayItem? {
        val videoId = handle.get<Long>("videoId") ?: -1L
        if (videoId >= 0) {
            val v = repo.get(videoId) ?: return null
            return itemFor(v)
        }
        val url = handle.get<String>("url").orEmpty()
        if (url.isBlank()) return null
        val connId = handle.get<Long>("connId") ?: -1L
        val headers = if (connId >= 0) repo.authHeaders(connId) else emptyMap()
        val title = handle.get<String>("title").orEmpty().ifBlank { url.substringAfterLast('/') }
        return PlayItem(url, title, -1L, emptyList(), 0L, 0L, headers)
    }

    suspend fun itemFor(v: VideoEntity): PlayItem {
        val s = settingsRepo.settings.first()
        val nearEnd = v.durationMs > 0 && v.lastPositionMs > v.durationMs - 10_000
        val start = if (s.resumePlayback && v.lastPositionMs > 0 && !nearEnd) v.lastPositionMs else 0L
        val subs = v.subtitleUris.lines().filter { it.contains('\t') }
            .map { SubFile(it.substringBefore('\t'), it.substringAfter('\t')) }
        return PlayItem(v.uri, v.title.substringBeforeLast('.').ifBlank { v.title }, v.id, subs, start, v.sizeBytes, emptyMap())
    }

    suspend fun nextAfter(id: Long): VideoEntity? = if (id < 0) null else repo.nextAfter(id)

    /** Next video for the chosen repeat mode, or null when there is none (never the same video). */
    suspend fun nextFor(id: Long, mode: RepeatPlayMode): VideoEntity? {
        if (id < 0) return null
        val n = when (mode) {
            RepeatPlayMode.SHUFFLE -> repo.randomOther(id)
            RepeatPlayMode.ALL -> repo.nextAfter(id) ?: repo.firstInQueue(id)
            else -> repo.nextAfter(id)
        }
        return n?.takeIf { it.id != id }
    }

    suspend fun previousOf(id: Long): VideoEntity? = if (id < 0) null else repo.previousBefore(id)
    fun savePosition(id: Long, pos: Long) = repo.savePosition(id, pos)
    fun updateSettings(t: (AppSettings) -> AppSettings) { viewModelScope.launch { settingsRepo.update(t) } }
}
