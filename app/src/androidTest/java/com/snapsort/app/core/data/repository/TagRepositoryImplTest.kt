package com.snapsort.app.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.dao.buildFtsQuery
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tag changes must keep the FTS index in sync in the same
 * transaction: attaching a tag makes it searchable immediately,
 * detaching/deleting stops it matching — no stale tag text.
 *
 * Run with `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class TagRepositoryImplTest {

    private lateinit var database: SnapSortDatabase
    private lateinit var repository: TagRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            SnapSortDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = TagRepositoryImpl(
            database = database,
            screenshotDao = database.screenshotDao(),
            tagDao = database.tagDao(),
            ftsDao = database.screenshotFtsDao(),
            folderDao = database.folderDao(),
            ioDispatcher = Dispatchers.IO,
            defaultDispatcher = Dispatchers.Default
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun seedScreenshot(mediaStoreId: Long, ocrText: String): Long {
        val id = database.screenshotDao().insert(
            ScreenshotEntity(
                mediaStoreId = mediaStoreId,
                contentUri = "content://media/external/images/media/$mediaStoreId",
                displayName = "Screenshot_$mediaStoreId.png",
                dateTakenMillis = 1_700_000_000_000L,
                dateAddedMillis = 1_700_000_000_000L,
                width = 1080,
                height = 2400,
                fileSizeBytes = 123_456L,
                ocrText = ocrText
            )
        )
        database.screenshotFtsDao().upsert(
            ScreenshotFts(rowid = id, ocrText = ocrText, tagsText = "", folderName = "")
        )
        return id
    }

    @Test
    fun attachAndDetachTagUpdateSearchImmediately() = runTest {
        val ftsDao = database.screenshotFtsDao()
        val screenshotId = seedScreenshot(3101L, "Coffee receipt")
        val tagId = repository.create("Urgent", 0)

        assertEquals(0, ftsDao.searchOnce(buildFtsQuery("urg")!!).size)

        repository.attachTag(screenshotId, tagId)
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("urg")!!).size)
        // The original OCR text is still searchable after the rewrite.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("coffee")!!).size)

        repository.detachTag(screenshotId, tagId)
        assertEquals(0, ftsDao.searchOnce(buildFtsQuery("urg")!!).size)
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("coffee")!!).size)
    }

    @Test
    fun deletingTagRefreshesEveryCarrierAndCleansLinks() = runTest {
        val ftsDao = database.screenshotFtsDao()
        val tagDao = database.tagDao()
        val first = seedScreenshot(3102L, "Coffee receipt")
        val second = seedScreenshot(3103L, "Team meeting notes")
        val tagId = repository.create("Urgent", 0)

        repository.attachTag(first, tagId)
        repository.attachTag(second, tagId)
        assertEquals(2, ftsDao.searchOnce(buildFtsQuery("urgent")!!).size)

        repository.delete(tagId)

        assertEquals(0, ftsDao.searchOnce(buildFtsQuery("urgent")!!).size)
        assertTrue(tagDao.getTagsForScreenshot(first).isEmpty())
        assertTrue(tagDao.getTagsForScreenshot(second).isEmpty())
        assertTrue(tagDao.getScreenshotIdsForTag(tagId).isEmpty())
        // OCR text unaffected by the tag deletion.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("meeting")!!).size)
    }
}
