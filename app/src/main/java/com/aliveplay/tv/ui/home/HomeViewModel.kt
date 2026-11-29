package com.aliveplay.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.data.repo.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(repo: LibraryRepository) : ViewModel() {
    private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val continueWatching: StateFlow<List<VideoEntity>> = repo.videoDao.observeContinueWatching().state(emptyList())
    val recent: StateFlow<List<VideoEntity>> = repo.videoDao.observeRecent().state(emptyList())
    private val visible = repo.videoDao.observeVisible()
    val all: StateFlow<List<VideoEntity>> = visible.map { it.take(15) }.state(emptyList())
    val total: StateFlow<Int> = visible.map { it.size }.state(0)
    val hasFolders: StateFlow<Boolean> = repo.folders.map { it.isNotEmpty() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val status: StateFlow<String?> = repo.status

    init { repo.rescanAllAsync() }
}
