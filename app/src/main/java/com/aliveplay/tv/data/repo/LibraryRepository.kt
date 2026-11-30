package com.aliveplay.tv.data.repo
import com.aliveplay.tv.util.AppLog
import com.aliveplay.tv.domain.media.NaturalOrder
import com.aliveplay.tv.domain.media.EpisodeParser

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.aliveplay.tv.data.db.*
import com.aliveplay.tv.data.net.NetAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    val videoDao: VideoDao,
    val folderDao: FolderDao,
    val networkDao: NetworkConnectionDao,
    private val scanner: FolderScanner,
    private val mediaScanner: MediaStoreScanner,
    private val creds: CredentialStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()
    private var lastAutoScan = 0L

    /** Human-readable scan progress/errors for the UI; null when idle and healthy. */
    val status = MutableStateFlow<String?>(null)
    val folders = folderDao.observeAll()
    val connections = networkDao.observeAll()

    fun hasMediaPermission() = mediaScanner.hasPermission()

    /** Rescans picked (SAF) folders and, when allowed, every video on the device. */
    fun rescanAllAsync(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAutoScan < 60_000) return
        lastAutoScan = now
        scope.launch {
            scanMutex.withLock {
                scanFolders(folderDao.getAll().filter { !MediaStoreScanner.isDeviceFolder(it) })
                syncDevice()
            }
        }
    }

    fun syncDeviceAsync() {
        scope.launch { scanMutex.withLock { syncDevice() } }
    }

    private suspend fun syncDevice() {
        if (!mediaScanner.hasPermission()) return
        status.value = "Scanning device videos…"
        try {
            mediaScanner.sync()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status.value = "Device scan failed"
            AppLog.e("Scan", "device scan failed: ${e.javaClass.simpleName}")
            return
        }
        if (status.value == "Scanning device videos…") status.value = null
    }

    fun rescanAsync(folder: FolderEntity) {
        if (MediaStoreScanner.isDeviceFolder(folder)) { syncDeviceAsync(); return }
        scope.launch { scanMutex.withLock { scanFolders(listOf(folder)) } }
    }

    private suspend fun scanFolders(list: List<FolderEntity>) {
        val errors = ArrayList<String>()
        for (f in list) {
            status.value = "Scanning ${f.displayName}…"
            try {
                val r = scanner.scan(f)
                if (r is ScanResult.Error) errors.add("${f.displayName}: ${r.message}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors.add("${f.displayName}: scan failed")
                AppLog.e("Scan", "scan failed: ${e.javaClass.simpleName}")
            }
        }
        status.value = if (errors.isEmpty()) null else errors.joinToString("  |  ")
    }

    /** Returns an error message, or null on success. */
    suspend fun addFolder(uri: Uri): String? {
        try {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            return "Could not keep access to this folder. Pick it again and allow access."
        }
        val docId = try { DocumentsContract.getTreeDocumentId(uri) } catch (e: Exception) { return "Invalid folder" }
        val name = docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Storage" }
        val id = folderDao.insert(FolderEntity(treeUri = uri.toString(), displayName = name))
        if (id == -1L) return "This folder is already added"
        folderDao.getByUri(uri.toString())?.let { rescanAsync(it) }
        return null
    }

    fun setHidden(f: FolderEntity, hidden: Boolean) { scope.launch { folderDao.setHidden(f.id, hidden) } }

    fun removeFolder(f: FolderEntity) {
        if (MediaStoreScanner.isDeviceFolder(f)) { setHidden(f, true); return }
        scope.launch {
            videoDao.deleteForFolder(f.id)
            folderDao.delete(f)
            try { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(f.treeUri), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        }
    }

    suspend fun get(id: Long): VideoEntity? = videoDao.get(id)

    /**
     * Play order around [id]: episodes of the same show by season/episode when the file name
     * looks like an episode, otherwise the same folder in natural name order.
     */
    suspend fun queueFor(id: Long): List<VideoEntity> {
        val all = videoDao.observeVisible().first()
        val cur = all.firstOrNull { it.id == id } ?: return emptyList()
        val ep = EpisodeParser.parse(cur.title)
        return if (ep != null) {
            all.mapNotNull { v -> EpisodeParser.parse(v.title)?.takeIf { it.show == ep.show }?.let { v to it } }
                .sortedWith(compareBy<Pair<VideoEntity, com.aliveplay.tv.domain.media.EpisodeInfo>>({ it.second.season }, { it.second.episode }))
                .map { it.first }
        } else {
            all.filter { it.folderId == cur.folderId }.sortedWith { a, b -> NaturalOrder.compare(a.title, b.title) }
        }
    }

    suspend fun nextAfter(id: Long): VideoEntity? {
        val q = queueFor(id)
        val i = q.indexOfFirst { it.id == id }
        return if (i >= 0) q.getOrNull(i + 1) else null
    }

    suspend fun previousBefore(id: Long): VideoEntity? {
        val q = queueFor(id)
        val i = q.indexOfFirst { it.id == id }
        return if (i > 0) q[i - 1] else null
    }

    suspend fun firstInQueue(id: Long): VideoEntity? = queueFor(id).firstOrNull()

    suspend fun randomOther(id: Long): VideoEntity? =
        videoDao.observeVisible().first().filter { it.id != id }.randomOrNull()

    fun savePosition(id: Long, pos: Long) {
        if (id < 0) return
        scope.launch { runCatching { videoDao.savePosition(id, pos, System.currentTimeMillis()) } }
    }

    fun resetPosition(id: Long) { scope.launch { runCatching { videoDao.resetPosition(id) } } }
    fun setFavorite(id: Long, fav: Boolean) { scope.launch { runCatching { videoDao.setFavorite(id, fav) } } }
    fun clearHistory() { scope.launch { runCatching { videoDao.clearHistory() } } }

    // ---- network
    suspend fun addConnection(name: String, protocol: String, url: String, user: String, pass: String) {
        val id = networkDao.insert(NetworkConnectionEntity(name = name, protocol = protocol, url = url, username = user))
        creds.put(id, pass)
    }

    fun deleteConnection(c: NetworkConnectionEntity) {
        scope.launch { creds.remove(c.id); networkDao.delete(c) }
    }

    suspend fun authHeaders(connId: Long): Map<String, String> {
        val c = networkDao.get(connId) ?: return emptyMap()
        return NetAuth.basic(c.username, creds.get(c.id).orEmpty())
    }
}
