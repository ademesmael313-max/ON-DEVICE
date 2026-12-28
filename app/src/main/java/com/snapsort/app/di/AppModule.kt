package com.snapsort.app.di

import android.content.Context
import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.common.MainDispatcher
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.data.repository.FolderRepositoryImpl
import com.snapsort.app.core.data.repository.ScreenshotRepositoryImpl
import com.snapsort.app.core.data.repository.TagRepositoryImpl
import com.snapsort.app.domain.repository.FolderRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.TagRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

/** Application-scoped providers: dispatchers, preferences, repositories. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    @DefaultDispatcher
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Singleton
    @MainDispatcher
    fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main

    @Provides
    @Singleton
    fun provideUserPreferencesRepository(
        @ApplicationContext context: Context
    ): UserPreferencesRepository = UserPreferencesRepository(context)

    @Provides
    @Singleton
    fun provideScreenshotRepository(
        screenshotDao: ScreenshotDao,
        ftsDao: ScreenshotFtsDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): ScreenshotRepository = ScreenshotRepositoryImpl(
        screenshotDao = screenshotDao,
        ftsDao = ftsDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )

    @Provides
    @Singleton
    fun provideFolderRepository(
        folderDao: FolderDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): FolderRepository = FolderRepositoryImpl(
        folderDao = folderDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )

    /**
     * Concrete binding so Hilt can inject [FolderRepositoryImpl]
     * directly (used for built-in folder seeding). The interface
     * binding above still serves the screens.
     */
    @Provides
    @Singleton
    fun provideFolderRepositoryImpl(
        folderDao: FolderDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): FolderRepositoryImpl = FolderRepositoryImpl(
        folderDao = folderDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )

    @Provides
    @Singleton
    fun provideTagRepository(
        tagDao: TagDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): TagRepository = TagRepositoryImpl(
        tagDao = tagDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )
}
