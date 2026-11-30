package com.aliveplay.tv.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A folder the user granted via the Storage Access Framework (tree URI). */
@Entity(tableName = "folders", indices = [Index("treeUri", unique = true)])
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val treeUri: String,
    val displayName: String,
    val hidden: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "videos",
    indices = [
        Index("uri", unique = true), Index("folderId"), Index("title"),
        Index("lastPlayedAt"), Index("isFavorite"), Index("modifiedAt"),
    ],
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val title: String,
    val folderId: Long,
    val durationMs: Long = 0,        // 0 = not read yet, -1 = unreadable
    val sizeBytes: Long = 0,
    val modifiedAt: Long = 0,
    val isFavorite: Boolean = false,
    val lastPositionMs: Long = 0,
    val lastPlayedAt: Long = 0,
    val missing: Boolean = false,
    /** Sidecar subtitle files: "name\turi" entries separated by newlines. */
    val subtitleUris: String = "",
)

/** protocol: HTTP (direct file URL) or WEBDAV (browsable). Password lives in CredentialStore. */
@Entity(tableName = "network_connections")
data class NetworkConnectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val url: String,
    val username: String = "",
)
