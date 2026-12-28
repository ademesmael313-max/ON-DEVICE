package com.snapsort.app.di

import android.content.Context
import androidx.room.Room
import com.snapsort.app.data.local.SnapSortDatabase
import com.snapsort.app.data.local.dao.FolderDao
import com.snapsort.app.data.local.dao.ScreenshotDao
import com.snapsort.app.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.data.local.dao.TagDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** Database and DAO providers. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SnapSortDatabase {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return Room.databaseBuilder(
            context,
            SnapSortDatabase::class.java,
            SnapSortDatabase.DATABASE_NAME
        ).build()
    }

    @Provides
    fun provideScreenshotDao(db: SnapSortDatabase): ScreenshotDao = db.screenshotDao()

    @Provides
    fun provideFolderDao(db: SnapSortDatabase): FolderDao = db.folderDao()

    @Provides
    fun provideTagDao(db: SnapSortDatabase): TagDao = db.tagDao()

    @Provides
    fun provideScreenshotFtsDao(db: SnapSortDatabase): ScreenshotFtsDao = db.screenshotFtsDao()
}
