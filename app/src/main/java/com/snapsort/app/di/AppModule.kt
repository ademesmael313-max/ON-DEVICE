package com.snapsort.app.di

import android.content.Context
import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.common.MainDispatcher
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.dao.RuleDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.local.dao.RemovedMediaDao
import com.snapsort.app.core.data.billing.PlayBillingRepository
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.data.repository.FolderRepositoryImpl
import com.snapsort.app.core.data.repository.ExtractedFieldRepositoryImpl
import com.snapsort.app.core.data.repository.RuleRepositoryImpl
import com.snapsort.app.core.data.repository.ScanProgressRepositoryImpl
import com.snapsort.app.core.data.classify.KeywordListLoader
import com.snapsort.app.core.data.classify.RegexFieldExtractor
import com.snapsort.app.core.data.classify.RuleBasedClassifier
import com.snapsort.app.core.data.ocr.BitmapLoader
import com.snapsort.app.core.data.ocr.MlKitOcrEngine
import com.snapsort.app.core.data.repository.ScreenshotScannerRepositoryImpl
import com.snapsort.app.core.data.scanner.MediaStoreScanner
import com.snapsort.app.core.data.work.ScanScheduler
import com.snapsort.app.core.data.repository.ScreenshotRepositoryImpl
import com.snapsort.app.core.data.repository.TagRepositoryImpl
import com.snapsort.app.domain.repository.BillingRepository
import com.snapsort.app.domain.repository.FolderRepository
import com.snapsort.app.domain.repository.ExtractedFieldRepository
import com.snapsort.app.domain.repository.RuleRepository
import com.snapsort.app.domain.repository.ScanProgressRepository
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import com.snapsort.app.domain.classify.FieldExtractor
import com.snapsort.app.domain.classify.ScreenshotClassifier
import com.snapsort.app.domain.ocr.OcrEngine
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
        database: SnapSortDatabase,
        screenshotDao: ScreenshotDao,
        ftsDao: ScreenshotFtsDao,
        tagDao: TagDao,
        ocrLineDao: com.snapsort.app.core.data.local.dao.OcrLineDao,
        extractedFieldDao: com.snapsort.app.core.data.local.dao.ExtractedFieldDao,
        folderDao: FolderDao,
        removedMediaDao: RemovedMediaDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): ScreenshotRepository = ScreenshotRepositoryImpl(
        database = database,
        screenshotDao = screenshotDao,
        ftsDao = ftsDao,
        tagDao = tagDao,
        ocrLineDao = ocrLineDao,
        extractedFieldDao = extractedFieldDao,
        folderDao = folderDao,
        removedMediaDao = removedMediaDao,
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
        database: SnapSortDatabase,
        screenshotDao: ScreenshotDao,
        tagDao: TagDao,
        ftsDao: ScreenshotFtsDao,
        folderDao: FolderDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): TagRepository = TagRepositoryImpl(
        database = database,
        screenshotDao = screenshotDao,
        tagDao = tagDao,
        ftsDao = ftsDao,
        folderDao = folderDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )

    @Provides
    @Singleton
    fun provideRuleRepository(
        ruleDao: RuleDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): RuleRepository = RuleRepositoryImpl(
        ruleDao = ruleDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )

    @Provides
    @Singleton
    fun provideExtractedFieldRepository(
        extractedFieldDao: ExtractedFieldDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher
    ): ExtractedFieldRepository = ExtractedFieldRepositoryImpl(
        extractedFieldDao = extractedFieldDao,
        ioDispatcher = ioDispatcher,
        defaultDispatcher = defaultDispatcher
    )

    @Provides
    @Singleton
    fun provideScreenshotScannerRepository(
        scanner: MediaStoreScanner,
        userPreferencesRepository: UserPreferencesRepository,
        scheduler: ScanScheduler,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ): ScreenshotScannerRepository = ScreenshotScannerRepositoryImpl(
        scanner = scanner,
        userPreferencesRepository = userPreferencesRepository,
        scheduler = scheduler,
        ioDispatcher = ioDispatcher
    )

    /**
     * Single ML Kit client for the process lifetime (thread-safe;
     * the queue's semaphore still bounds concurrent recognitions).
     */
    @Provides
    @Singleton
    fun provideOcrEngine(): OcrEngine = MlKitOcrEngine()

    @Provides
    @Singleton
    fun provideBitmapLoader(
        @ApplicationContext context: Context
    ): BitmapLoader = BitmapLoader(context.contentResolver)

    /**
     * Rule-based classifier singleton: asset keyword lists load
     * once, lazily, on first classification (background thread).
     */
    @Provides
    @Singleton
    fun provideScreenshotClassifier(
        loader: KeywordListLoader
    ): ScreenshotClassifier = RuleBasedClassifier { loader.load() }

    @Provides
    @Singleton
    fun provideFieldExtractor(): FieldExtractor = RegexFieldExtractor()

    @Provides
    @Singleton
    fun provideScanProgressRepository(
        @ApplicationContext context: Context
    ): ScanProgressRepository = ScanProgressRepositoryImpl(context)

    /**
     * Play Billing subscription repository (singleton process-wide:
     * one BillingClient, auto-reconnection enabled).
     */
    @Provides
    @Singleton
    fun provideBillingRepository(
        @ApplicationContext context: Context,
        userPreferencesRepository: UserPreferencesRepository
    ): BillingRepository = PlayBillingRepository(context, userPreferencesRepository)
}
