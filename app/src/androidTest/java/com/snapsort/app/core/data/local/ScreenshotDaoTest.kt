package com.snapsort.app.core.data.local

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snapsort.app.core.data.local.dao.buildFtsQuery
import com.snapsort.app.core.data.local.entity.ExtractedFieldEntity
import com.snapsort.app.core.data.local.entity.RuleEntity
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * DAO tests against an in-memory Room database: insert, update,
 * delete, FTS search, paging, and the Phase 3 reference tables.
 * Run with `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotDaoTest {

    private lateinit var database: SnapSortDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            SnapSortDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun sampleScreenshot(
        mediaStoreId: Long = 1001L,
        ocrText: String = "Coffee receipt 42 dollars"
    ): ScreenshotEntity = ScreenshotEntity(
        mediaStoreId = mediaStoreId,
        contentUri = "content://media/external/images/media/$mediaStoreId",
        displayName = "Screenshot_$mediaStoreId.png",
        dateTakenMillis = 1_700_000_000_000L,
        dateAddedMillis = 1_700_000_000_000L,
        width = 1080,
        height = 2400,
        fileSizeBytes = 123_456L,
        ocrText = ocrText,
        category = "receipt"
    )

    @Test
    fun insertAndReadBack() = runTest {
        val dao = database.screenshotDao()
        val id = dao.insert(sampleScreenshot())

        assertTrue(id > 0)
        val loaded = dao.getById(id)
        assertNotNull(loaded)
        assertEquals(1001L, loaded!!.mediaStoreId)
        assertEquals("receipt", loaded.category)
        assertEquals("PENDING", loaded.ocrStatus)
        assertEquals(1, dao.count())
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun updateFavoriteAndOcrResult() = runTest {
        val dao = database.screenshotDao()
        val id = dao.insert(sampleScreenshot())

        dao.updateFavorite(id, true)
        assertEquals(true, dao.getById(id)!!.isFavorite)

        dao.updateOcrResult(
            id = id,
            ocrText = "Updated OCR text",
            ocrLanguage = "en",
            ocrStatus = "DONE",
            scannedAtMillis = 1_700_000_100_000L
        )
        val updated = dao.getById(id)!!
        assertEquals("Updated OCR text", updated.ocrText)
        assertEquals("DONE", updated.ocrStatus)
        assertEquals(1_700_000_100_000L, updated.scannedAtMillis)
    }

    @Test
    fun updateEntityAndDelete() = runTest {
        val dao = database.screenshotDao()
        val id = dao.insert(sampleScreenshot())
        val entity = dao.getById(id)!!.copy(category = "note")

        dao.update(entity)
        assertEquals("note", dao.getById(id)!!.category)

        dao.deleteById(id)
        assertEquals(0, dao.count())
        assertEquals(null, dao.getById(id))
    }

    @Test
    fun fullTextSearchFindsInsertedText() = runTest {
        val dao = database.screenshotDao()
        val ftsDao = database.screenshotFtsDao()
        val id = dao.insert(sampleScreenshot())
        ftsDao.upsert(
            ScreenshotFts(
                rowid = id,
                ocrText = "Coffee receipt 42 dollars",
                tagsText = "cafe",
                folderName = "Receipts"
            )
        )

        val byWord = ftsDao.searchOnce(buildFtsQuery("coffee")!!)
        assertEquals(1, byWord.size)
        assertEquals(id, byWord[0].id)

        // Prefix query: "cof" matches "Coffee".
        val byPrefix = ftsDao.searchOnce(buildFtsQuery("cof")!!)
        assertEquals(1, byPrefix.size)

        // Tag text is indexed too.
        val byTag = ftsDao.searchOnce(buildFtsQuery("cafe")!!)
        assertEquals(1, byTag.size)

        val noMatch = ftsDao.searchOnce(buildFtsQuery("airport")!!)
        assertEquals(0, noMatch.size)
    }

    @Test
    fun partialWordsMatchAndTokensAreAnded() = runTest {
        val dao = database.screenshotDao()
        val ftsDao = database.screenshotFtsDao()
        val id = dao.insert(sampleScreenshot())
        ftsDao.upsert(
            ScreenshotFts(
                rowid = id,
                ocrText = "Coffee receipt 42 dollars",
                tagsText = "cafe urgent",
                folderName = "Receipts"
            )
        )

        // Partial word: bare prefix term matches the longer token.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("coff")!!).size)
        // Partial second word in a multi-token query.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("coffee rec")!!).size)
        // Tag-name partial word.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("urg")!!).size)
        // AND semantics: one unmatched token excludes the row.
        assertEquals(0, ftsDao.searchOnce(buildFtsQuery("coffee airport")!!).size)
    }

    @Test
    fun unicode61HandlesCaseAccentsAndPunctuation() = runTest {
        val dao = database.screenshotDao()
        val ftsDao = database.screenshotFtsDao()
        val id = dao.insert(
            sampleScreenshot(
                mediaStoreId = 1002L,
                ocrText = "Café Übermensch — naïve résumé, Zürich!"
            )
        )
        ftsDao.upsert(
            ScreenshotFts(
                rowid = id,
                ocrText = "Café Übermensch — naïve résumé, Zürich!",
                tagsText = "",
                folderName = ""
            )
        )

        // Diacritic-insensitive: plain ASCII finds accented tokens.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("cafe")!!).size)
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("uber")!!).size)
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("naive")!!).size)
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("resume")!!).size)
        // Case-insensitive prefix on a non-ASCII token.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("ZÜR")!!).size)
        // Punctuation separates tokens: "naïve" sits after an em
        // dash and before a comma, yet is findable on its own.
        assertEquals(1, ftsDao.searchOnce(buildFtsQuery("naive resume")!!).size)
    }

    @Test
    fun pagingSourceLoadsRows() = runTest {
        val dao = database.screenshotDao()
        dao.insert(sampleScreenshot(mediaStoreId = 2001L))
        dao.insert(sampleScreenshot(mediaStoreId = 2002L))

        val result = dao.pagingAll().load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 10, placeholdersEnabled = false)
        )
        val page = result as PagingSource.LoadResult.Page
        assertEquals(2, page.data.size)
    }

    @Test
    fun pendingOcrQueueIsNewestFirstAndRespectsAttempts() = runTest {
        val dao = database.screenshotDao()
        val older = dao.insert(
            sampleScreenshot(mediaStoreId = 5001L).copy(
                dateTakenMillis = 1_700_000_000_000L,
                ocrStatus = "PENDING"
            )
        )
        val newer = dao.insert(
            sampleScreenshot(mediaStoreId = 5002L).copy(
                dateTakenMillis = 1_700_000_500_000L,
                ocrStatus = "FAILED",
                ocrAttempts = 1
            )
        )
        dao.insert(
            sampleScreenshot(mediaStoreId = 5003L).copy(
                dateTakenMillis = 1_700_001_000_000L,
                ocrStatus = "DONE"
            )
        )
        dao.insert(
            sampleScreenshot(mediaStoreId = 5004L).copy(
                dateTakenMillis = 1_700_001_500_000L,
                ocrStatus = "FAILED",
                ocrAttempts = 3
            )
        )

        val pending = dao.getPendingOcr(
            statuses = listOf("PENDING", "FAILED"),
            maxAttempts = 3,
            limit = 50
        )
        // Newest (FAILED, attempts=1) first, then the older PENDING.
        // DONE and exhausted (attempts=3) rows are excluded.
        assertEquals(listOf(newer, older), pending.map { it.id })
        assertEquals(2, dao.countPendingOcr(listOf("PENDING", "FAILED"), 3))

        dao.updateOcrStatus(newer, "PROCESSING", 2)
        dao.resetProcessingToPending()
        assertEquals("PENDING", dao.getById(newer)!!.ocrStatus)
    }

    @Test
    fun unclassifiedQueueSkipsCorrectedAndReviewedRows() = runTest {
        val dao = database.screenshotDao()
        val older = dao.insert(
            sampleScreenshot(mediaStoreId = 6001L).copy(
                dateTakenMillis = 1_700_000_000_000L,
                ocrStatus = "DONE",
                category = null
            )
        )
        val newer = dao.insert(
            sampleScreenshot(mediaStoreId = 6002L).copy(
                dateTakenMillis = 1_700_000_500_000L,
                ocrStatus = "DONE",
                category = null
            )
        )
        // Already parked in Needs review: not queued again.
        dao.insert(
            sampleScreenshot(mediaStoreId = 6003L).copy(
                dateTakenMillis = 1_700_001_000_000L,
                ocrStatus = "DONE",
                category = null,
                isNeedsReview = true
            )
        )
        // User-corrected: automatic classification must never touch it.
        dao.insert(
            sampleScreenshot(mediaStoreId = 6004L).copy(
                dateTakenMillis = 1_700_001_500_000L,
                ocrStatus = "DONE",
                category = "RECEIPT",
                isUserCorrected = true
            )
        )
        // Not OCR'd yet.
        dao.insert(
            sampleScreenshot(mediaStoreId = 6005L).copy(
                dateTakenMillis = 1_700_002_000_000L,
                ocrStatus = "PENDING",
                category = null
            )
        )

        val unclassified = dao.getUnclassified(limit = 50)
        assertEquals(listOf(newer, older), unclassified.map { it.id })
        assertEquals(2, dao.countUnclassified())

        dao.updateClassification(
            id = older,
            category = "RECEIPT",
            folderId = 1L,
            confidence = 0.9f,
            needsReview = false,
            userCorrected = false
        )
        val updated = dao.getById(older)!!
        assertEquals("RECEIPT", updated.category)
        assertEquals(1L, updated.folderId)
        assertEquals(0.9f, updated.categoryConfidence, 0.001f)
        assertEquals(false, updated.isNeedsReview)
        assertEquals(false, updated.isUserCorrected)
    }

    @Test
    fun rulesRoundTrip() = runTest {
        val ruleDao = database.ruleDao()
        val id = ruleDao.insert(
            RuleEntity(
                name = "Coffee receipts",
                keyword = "coffee",
                folderId = 1L,
                category = "receipt",
                createdAtMillis = 1_700_000_000_000L
            )
        )

        assertEquals(1, ruleDao.count())
        assertEquals("coffee", ruleDao.getById(id)!!.keyword)

        ruleDao.setEnabled(id, false)
        assertEquals(false, ruleDao.getById(id)!!.isEnabled)
        assertEquals(0, ruleDao.observeEnabled().first().size)

        ruleDao.deleteById(id)
        assertEquals(0, ruleDao.count())
    }

    @Test
    fun extractedFieldsRoundTrip() = runTest {
        val dao = database.screenshotDao()
        val fieldDao = database.extractedFieldDao()
        val screenshotId = dao.insert(sampleScreenshot())

        fieldDao.insert(
            ExtractedFieldEntity(
                screenshotId = screenshotId,
                type = "AMOUNT",
                value = "42"
            )
        )
        fieldDao.insert(
            ExtractedFieldEntity(
                screenshotId = screenshotId,
                type = "DATE",
                value = "2024-01-15"
            )
        )

        val fields = fieldDao.getForScreenshot(screenshotId)
        assertEquals(2, fields.size)

        fieldDao.deleteForScreenshot(screenshotId)
        assertEquals(0, fieldDao.getForScreenshot(screenshotId).size)
    }
}
