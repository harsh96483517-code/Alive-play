package com.aliveplay.tv.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** 1 -> 2: indexes for sorting, history and favorites. No data is touched. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_title` ON `videos` (`title`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_lastPlayedAt` ON `videos` (`lastPlayedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_isFavorite` ON `videos` (`isFavorite`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_modifiedAt` ON `videos` (`modifiedAt`)")
    }
}
