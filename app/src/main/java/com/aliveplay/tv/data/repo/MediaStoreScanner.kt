package com.aliveplay.tv.data.repo

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.aliveplay.tv.data.db.FolderDao
import com.aliveplay.tv.data.db.FolderEntity
import com.aliveplay.tv.data.db.VideoDao
import com.aliveplay.tv.data.db.VideoEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finds every video on the device (internal storage, USB, SD card) through MediaStore and
 * groups them into folders automatically. Needs the normal "videos" runtime permission.
 */
@Singleton
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val folderDao: FolderDao,
    private val videoDao: VideoDao,
) {
    companion object {
        const val PREFIX = "mediastore:"
        fun isDeviceFolder(f: FolderEntity) = f.treeUri.startsWith(PREFIX)
        fun permission(): String =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx, permission()) == PackageManager.PERMISSION_GRANTED

    private class Row(val id: Long, val name: String, val path: String, val size: Long, val durationMs: Long, val modifiedMs: Long)

    /** Returns the number of videos found, or -1 if the permission is missing. */
    suspend fun sync(): Int = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext -1
        val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val rows = ArrayList<Row>()
        ctx.contentResolver.query(
            collection,
            arrayOf(
                MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DURATION, MediaStore.Video.Media.DATE_MODIFIED,
            ),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(2) ?: continue
                rows.add(Row(c.getLong(0), c.getString(1) ?: path.substringAfterLast('/'), path, c.getLong(3), c.getLong(4), c.getLong(5) * 1000))
            }
        }

        val seenKeys = HashSet<String>()
        for ((dir, list) in rows.groupBy { it.path.substringBeforeLast('/') }) {
            val key = PREFIX + dir
            seenKeys.add(key)
            val folder = folderDao.getByUri(key) ?: run {
                folderDao.insert(FolderEntity(treeUri = key, displayName = dir.substringAfterLast('/').ifBlank { "Videos" }))
                folderDao.getByUri(key)
            } ?: continue

            val existing = videoDao.getForFolder(folder.id).associateBy { it.uri }
            val live = HashSet<String>()
            val upserts = list.map { r ->
                val uri = ContentUris.withAppendedId(collection, r.id).toString()
                live.add(uri)
                val old = existing[uri]
                val dur = if (r.durationMs > 0) r.durationMs else -1L
                old?.copy(title = r.name, sizeBytes = r.size, modifiedAt = r.modifiedMs, durationMs = dur, missing = false)
                    ?: VideoEntity(uri = uri, title = r.name, folderId = folder.id, durationMs = dur, sizeBytes = r.size, modifiedAt = r.modifiedMs)
            }
            upserts.chunked(200).forEach { videoDao.upsertAll(it) }
            existing.values.filter { it.uri !in live && !it.missing }.map { it.id }.chunked(400).forEach { videoDao.setMissing(it, true) }
        }

        // Device folders that no longer contain any video.
        for (f in folderDao.getAll().filter { isDeviceFolder(it) && it.treeUri !in seenKeys }) {
            videoDao.getForFolder(f.id).filter { !it.missing }.map { it.id }.chunked(400).forEach { videoDao.setMissing(it, true) }
        }
        rows.size
    }
}
