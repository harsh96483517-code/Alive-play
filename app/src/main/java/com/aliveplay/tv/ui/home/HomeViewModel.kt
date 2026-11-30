package com.aliveplay.tv.ui.home
import com.aliveplay.tv.domain.model.isAudio
import kotlinx.coroutines.Dispatchers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aliveplay.tv.BuildConfig
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.data.net.UpdateChecker
import com.aliveplay.tv.data.net.UpdateInfo
import com.aliveplay.tv.data.prefs.SettingsRepository
import com.aliveplay.tv.data.repo.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repo: LibraryRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val continueWatching: StateFlow<List<VideoEntity>> = repo.videoDao.observeContinueWatching().state(emptyList())
    val recent: StateFlow<List<VideoEntity>> = repo.videoDao.observeRecent().state(emptyList())
    private val visible = repo.videoDao.observeVisible()
    val all: StateFlow<List<VideoEntity>> = visible.map { l -> l.filter { !it.isAudio() }.take(15) }.state(emptyList())
    val total: StateFlow<Int> = visible.map { l -> l.count { !it.isAudio() } }.state(0)
    val recentlyAdded: StateFlow<List<VideoEntity>> =
        visible.map { l -> l.filter { !it.isAudio() }.sortedByDescending { it.modifiedAt }.take(15) }.flowOn(Dispatchers.Default).state(emptyList())
    val favorites: StateFlow<List<VideoEntity>> =
        visible.map { l -> l.filter { it.isFavorite }.take(15) }.flowOn(Dispatchers.Default).state(emptyList())
    val hasFolders: StateFlow<Boolean> = repo.folders.map { it.isNotEmpty() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val status: StateFlow<String?> = repo.status
    val updateInfo = MutableStateFlow<UpdateInfo?>(null)
    var askedPermission = false

    fun hasPermission() = repo.hasMediaPermission()
    fun scanDevice() = repo.syncDeviceAsync()

    init {
        repo.rescanAllAsync()
        viewModelScope.launch {
            val s = settingsRepo.settings.first()
            if (s.autoUpdateCheck && s.updateRepo.isNotBlank()) {
                UpdateChecker.check(s.updateRepo, BuildConfig.VERSION_NAME).onSuccess { updateInfo.value = it }
            }
        }
    }
}
