package com.aliveplay.tv.di
import com.aliveplay.tv.data.db.MIGRATION_1_2

import android.content.Context
import androidx.room.Room
import com.aliveplay.tv.data.db.AliveDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun database(@ApplicationContext c: Context): AliveDatabase =
        Room.databaseBuilder(c, AliveDatabase::class.java, "alive.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides fun folderDao(db: AliveDatabase) = db.folderDao()
    @Provides fun videoDao(db: AliveDatabase) = db.videoDao()
    @Provides fun networkDao(db: AliveDatabase) = db.networkDao()
}
