package com.snapsort.app.di

import android.content.Context
import androidx.room.Room
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.dao.OcrLineDao
import com.snapsort.app.core.data.local.dao.RuleDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.local.dao.RemovedMediaDao
import com.snapsort.app.core.data.local.migrations.MIGRATION_1_2
import com.snapsort.app.core.data.local.migrations.MIGRATION_2_3
import com.snapsort.app.core.data.local.migrations.MIGRATION_3_4
import com.snapsort.app.core.data.local.migrations.MIGRATION_4_5
import com.snapsort.app.core.data.local.migrations.MIGRATION_5_6
import com.snapsort.app.core.data.local.migrations.MIGRATION_6_7
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Database and DAO providers. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SnapSortDatabase {
        return Room.databaseBuilder(
            context,
            SnapSortDatabase::class.java,
            SnapSortDatabase.DATABASE_NAME
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .build()
    }

    @Provides
    fun provideScreenshotDao(db: SnapSortDatabase): ScreenshotDao = db.screenshotDao()

    @Provides
    fun provideFolderDao(db: SnapSortDatabase): FolderDao = db.folderDao()

    @Provides
    fun provideTagDao(db: SnapSortDatabase): TagDao = db.tagDao()

    @Provides
    fun provideScreenshotFtsDao(db: SnapSortDatabase): ScreenshotFtsDao = db.screenshotFtsDao()

    @Provides
    fun provideRuleDao(db: SnapSortDatabase): RuleDao = db.ruleDao()

    @Provides
    fun provideExtractedFieldDao(db: SnapSortDatabase): ExtractedFieldDao =
        db.extractedFieldDao()

    @Provides
    fun provideOcrLineDao(db: SnapSortDatabase): OcrLineDao = db.ocrLineDao()

    @Provides
    fun provideRemovedMediaDao(db: SnapSortDatabase): RemovedMediaDao = db.removedMediaDao()
}
