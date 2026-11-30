package com.aliveplay.tv.data.repo
import com.aliveplay.tv.domain.media.SubtitleMatcher

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.aliveplay.tv.data.db.FolderEntity
import com.aliveplay.tv.data.db.VideoDao
import com.aliveplay.tv.data.db.VideoEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ScanResult {
    data class Ok(val count: Int) : ScanResult
    data class Error(val message: String) : ScanResult
}

/** Scans a SAF tree for video files and sidecar subtitles, off the main thread. */
@Singleton
class FolderScanner @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val videoDao: VideoDao,
) {
    companion object {
        val VIDEO_EXT = setOf("mkv", "mp4", "m4v", "avi", "mov", "webm", "ts", "mts", "m2ts", "flv", "wmv", "mpg", "mpeg", "3gp", "vob", "ogv")
        val AUDIO_EXT = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus")
        val SUB_EXT = setOf("srt", "ass", "ssa", "vtt", "ttml", "dfxp")
    }

    private data class Doc(val id: String, val name: String, val mime: String?, val size: Long, val modified: Long)

    private fun list(tree: Uri, parentId: String): List<Doc>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        return try {
            ctx.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                ),
                null, null, null,
            )?.use { c ->
                val out = ArrayList<Doc>()
                while (c.moveToNext()) {
                    out.add(Doc(c.getString(0) ?: continue, c.getString(1) ?: "", c.getString(2), c.getLong(3), c.getLong(4)))
                }
                out
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun scan(folder: FolderEntity): ScanResult = withContext(Dispatchers.IO) {
        val tree = Uri.parse(folder.treeUri)
        val rootId = try {
            DocumentsContract.getTreeDocumentId(tree)
        } catch (e: Exception) {
            return@withContext ScanResult.Error("Folder not accessible")
        }

        val found = ArrayList<VideoEntity>()
        val stack = ArrayDeque<String>()
        stack.addLast(rootId)
        while (stack.isNotEmpty()) {
            ensureActive()
            val dir = stack.removeLast()
            val docs = list(tree, dir)
            if (docs == null) {
                if (dir == rootId) return@withContext ScanResult.Error("Storage disconnected or permission lost")
                continue
            }
            val subs = docs.filter { it.name.substringAfterLast('.', "").lowercase() in SUB_EXT }
            for (d in docs) {
                if (d.mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (!d.name.startsWith(".")) stack.addLast(d.id)
                    continue
                }
                val ext = d.name.substringAfterLast('.', "").lowercase()
                if (ext !in VIDEO_EXT && ext !in AUDIO_EXT && d.mime?.startsWith("video/") != true && d.mime?.startsWith("audio/") != true) continue
                val subLines = subs.filter { SubtitleMatcher.matches(d.name, it.name) }
                    .joinToString("\n") { it.name + "\t" + DocumentsContract.buildDocumentUriUsingTree(tree, it.id) }
                found.add(
                    VideoEntity(
                        uri = DocumentsContract.buildDocumentUriUsingTree(tree, d.id).toString(),
                        title = d.name,
                        folderId = folder.id,
                        sizeBytes = d.size,
                        modifiedAt = d.modified,
                        subtitleUris = subLines,
                    )
                )
            }
        }

        val existing = videoDao.getForFolder(folder.id).associateBy { it.uri }
        val upserts = found.map { n ->
            val old = existing[n.uri]
            if (old == null) n else old.copy(
                title = n.title, sizeBytes = n.sizeBytes, modifiedAt = n.modifiedAt,
                subtitleUris = n.subtitleUris, missing = false,
                durationMs = if (old.sizeBytes == n.sizeBytes) old.durationMs else 0,
            )
        }
        upserts.chunked(200).forEach { videoDao.upsertAll(it) }

        val liveUris = found.map { it.uri }.toHashSet()
        val gone = existing.values.filter { it.uri !in liveUris && !it.missing }.map { it.id }
        gone.chunked(400).forEach { videoDao.setMissing(it, true) }

        // Second pass: durations (slow, so after the list is visible).
        for (v in videoDao.getForFolder(folder.id).filter { it.durationMs == 0L && !it.missing }) {
            ensureActive()
            videoDao.setDuration(v.id, readDuration(v.uri))
        }
        ScanResult.Ok(found.size)
    }

    private fun readDuration(uri: String): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, Uri.parse(uri))
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: -1L
        } catch (e: Exception) {
            -1L
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }
}
