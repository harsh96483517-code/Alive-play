package com.aliveplay.tv.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun get(id: Long): FolderEntity?

    @Query("SELECT * FROM folders WHERE treeUri = :uri")
    suspend fun getByUri(uri: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(folder: FolderEntity): Long

    @Query("UPDATE folders SET hidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Delete
    suspend fun delete(folder: FolderEntity)
}

@Dao
interface VideoDao {
    @Query("SELECT v.* FROM videos v JOIN folders f ON f.id = v.folderId WHERE f.hidden = 0 AND v.missing = 0 ORDER BY v.title COLLATE NOCASE")
    fun observeVisible(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE folderId = :folderId AND missing = 0 ORDER BY title COLLATE NOCASE")
    fun observeByFolder(folderId: Long): Flow<List<VideoEntity>>

    @Query("SELECT v.* FROM videos v JOIN folders f ON f.id = v.folderId WHERE f.hidden = 0 AND v.missing = 0 AND v.lastPositionMs > 0 ORDER BY v.lastPlayedAt DESC LIMIT 30")
    fun observeContinueWatching(): Flow<List<VideoEntity>>

    @Query("SELECT v.* FROM videos v JOIN folders f ON f.id = v.folderId WHERE f.hidden = 0 AND v.missing = 0 AND v.lastPlayedAt > 0 ORDER BY v.lastPlayedAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun get(id: Long): VideoEntity?

    @Query("SELECT * FROM videos WHERE folderId = :folderId")
    suspend fun getForFolder(folderId: Long): List<VideoEntity>

    @Upsert
    suspend fun upsertAll(videos: List<VideoEntity>)

    @Query("UPDATE videos SET lastPositionMs = :pos, lastPlayedAt = :now WHERE id = :id")
    suspend fun savePosition(id: Long, pos: Long, now: Long)

    @Query("UPDATE videos SET lastPositionMs = 0 WHERE id = :id")
    suspend fun resetPosition(id: Long)

    @Query("UPDATE videos SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)

    @Query("UPDATE videos SET durationMs = :dur WHERE id = :id")
    suspend fun setDuration(id: Long, dur: Long)

    @Query("UPDATE videos SET missing = :missing WHERE id IN (:ids)")
    suspend fun setMissing(ids: List<Long>, missing: Boolean)

    @Query("DELETE FROM videos WHERE folderId = :folderId")
    suspend fun deleteForFolder(folderId: Long)

    @Query("UPDATE videos SET lastPositionMs = 0, lastPlayedAt = 0")
    suspend fun clearHistory()

    @Query("SELECT COUNT(*) FROM videos WHERE missing = 0")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM videos WHERE missing = 0 AND isFavorite = 1")
    suspend fun countFavorites(): Int
}

@Dao
interface NetworkConnectionDao {
    @Query("SELECT * FROM network_connections ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<NetworkConnectionEntity>>

    @Query("SELECT * FROM network_connections WHERE id = :id")
    suspend fun get(id: Long): NetworkConnectionEntity?

    @Insert
    suspend fun insert(c: NetworkConnectionEntity): Long

    @Delete
    suspend fun delete(c: NetworkConnectionEntity)
}
