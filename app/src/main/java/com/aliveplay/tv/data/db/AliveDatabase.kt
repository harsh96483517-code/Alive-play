package com.aliveplay.tv.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FolderEntity::class, VideoEntity::class, NetworkConnectionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AliveDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun videoDao(): VideoDao
    abstract fun networkDao(): NetworkConnectionDao
}
