package com.snapsort.app.core.data.rules

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.entity.ExtractedFieldEntity
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import com.snapsort.app.core.data.repository.RuleRepositoryImpl
import com.snapsort.app.core.data.repository.ScreenshotRepositoryImpl
import com.snapsort.app.core.data.repository.TagRepositoryImpl
import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleActionType
import com.snapsort.app.domain.model.RuleConditionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end rule application against a real (in-memory) Room
 * database: ordered rules file/tag/favorite existing screenshots,
 * user-corrected rows are never touched, re-applying is a no-op,
 * and undo restores the exact prior state (folder, category,
 * favorite, tags).
 *
 * Run with `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RuleApplicationTest {

    private lateinit var database: SnapSortDatabase
    private lateinit var screenshots: ScreenshotRepositoryImpl
    private lateinit var tags: TagRepositoryImpl
    private lateinit var rules: RuleRepositoryImpl
    private lateinit var service: RuleApplicationService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            SnapSortDatabase::class.java
        ).allowMainThreadQueries().build()

        screenshots = ScreenshotRepositoryImpl(
            database = database,
            screenshotDao = database.screenshotDao(),
            ftsDao = database.screenshotFtsDao(),
            tagDao = database.tagDao(),
            ocrLineDao = database.ocrLineDao(),
            extractedFieldDao = database.extractedFieldDao(),
            folderDao = database.folderDao(),
            removedMediaDao = database.removedMediaDao(),
            ioDispatcher = Dispatchers.IO,
            defaultDispatcher = Dispatchers.Default
        )
        tags = TagRepositoryImpl(
            database = database,
            screenshotDao = database.screenshotDao(),
            tagDao = database.tagDao(),
            ftsDao = database.screenshotFtsDao(),
            folderDao = database.folderDao(),
            ioDispatcher = Dispatchers.IO,
            defaultDispatcher = Dispatchers.Default
        )
        rules = RuleRepositoryImpl(
            ruleDao = database.ruleDao(),
            ioDispatcher = Dispatchers.IO,
            defaultDispatcher = Dispatchers.Default
        )
        service = RuleApplicationService(
            screenshotDao = database.screenshotDao(),
            extractedFieldDao = database.extractedFieldDao(),
            ruleDao = database.ruleDao(),
            screenshotRepository = screenshots,
            tagRepository = tags,
            ioDispatcher = Dispatchers.IO
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun seedScreenshot(
        mediaStoreId: Long,
        ocrText: String,
        amounts: List<String> = emptyList(),
        isUserCorrected: Boolean = false,
        folderId: Long? = null,
        category: String? = null
    ): Long {
        val id = database.screenshotDao().insert(
            ScreenshotEntity(
                mediaStoreId = mediaStoreId,
                contentUri = "content://media/external/images/media/$mediaStoreId",
                displayName = "Screenshot_$mediaStoreId.png",
                dateTakenMillis = 1_700_000_000_000L + mediaStoreId,
                dateAddedMillis = 1_700_000_000_000L + mediaStoreId,
                width = 1080,
                height = 2400,
                fileSizeBytes = 123_456L,
                ocrStatus = OcrStatus.DONE.name,
                ocrText = ocrText,
                category = category,
                folderId = folderId,
                isUserCorrected = isUserCorrected
            )
        )
        database.screenshotFtsDao().upsert(
            ScreenshotFts(rowid = id, ocrText = ocrText, tagsText = "", folderName = "")
        )
        amounts.forEach { value ->
            database.extractedFieldDao().insert(
                ExtractedFieldEntity(screenshotId = id, type = "AMOUNT", value = value)
            )
        }
        return id
    }

    private suspend fun seedRule(rule: Rule) {
        rules.upsert(rule)
    }

    @Test
    fun applyToExistingRespectsOrderCorrectionsAndUndo() = runTest {
        BuiltInFolders.defaults(1_700_000_000_000L)
            .forEach { database.folderDao().insert(it) }

        // A: matches everything (coffee text + amount 6000 > 5000).
        val a = seedScreenshot(1L, "Coffee receipt total", amounts = listOf("6000 ETB"))
        // B: user-corrected — rules must never touch it.
        val b = seedScreenshot(
            2L, "Coffee chat", isUserCorrected = true,
            folderId = BuiltInFolders.ADDRESSES_ID, category = "ADDRESS"
        )
        // C: coffee text, small amount (no favorite).
        val c = seedScreenshot(3L, "coffee beans", amounts = listOf("10 ETB"))

        seedRule(
            Rule(
                id = 0L, name = "Coffee to receipts", keyword = "coffee",
                folderId = BuiltInFolders.RECEIPTS_ID, category = "RECEIPT",
                isEnabled = true, sortOrder = 0, createdAtMillis = 1L
            )
        )
        seedRule(
            Rule(
                id = 0L, name = "Tag drinks", keyword = "coffee",
                isEnabled = true, sortOrder = 1, createdAtMillis = 2L,
                actionType = RuleActionType.ADD_TAG, tagName = "Drinks"
            )
        )
        seedRule(
            Rule(
                id = 0L, name = "Big spend favorite", keyword = "",
                isEnabled = true, sortOrder = 2, createdAtMillis = 3L,
                conditionType = RuleConditionType.AMOUNT_ABOVE,
                amountThreshold = 5000.0,
                actionType = RuleActionType.SET_FAVORITE
            )
        )
        // Losing folder rule: same match, later priority.
        seedRule(
            Rule(
                id = 0L, name = "Coffee to addresses", keyword = "coffee",
                folderId = BuiltInFolders.ADDRESSES_ID, category = "ADDRESS",
                isEnabled = true, sortOrder = 3, createdAtMillis = 4L
            )
        )

        assertEquals(2, service.applyRulesToExisting())

        val aAfter = screenshots.getById(a)!!
        assertEquals(BuiltInFolders.RECEIPTS_ID, aAfter.folderId)
        assertEquals("RECEIPT", aAfter.category)
        assertTrue(aAfter.isFavorite)
        assertEquals(
            listOf("Drinks"),
            tags.tagsForScreenshot(a).map { it.name }
        )

        val cAfter = screenshots.getById(c)!!
        assertEquals(BuiltInFolders.RECEIPTS_ID, cAfter.folderId)
        assertEquals("RECEIPT", cAfter.category)
        assertFalse(cAfter.isFavorite)
        assertEquals(
            listOf("Drinks"),
            tags.tagsForScreenshot(c).map { it.name }
        )

        // User-corrected row untouched.
        val bAfter = screenshots.getById(b)!!
        assertEquals(BuiltInFolders.ADDRESSES_ID, bAfter.folderId)
        assertEquals("ADDRESS", bAfter.category)
        assertTrue(tags.tagsForScreenshot(b).isEmpty())

        // Re-applying is a no-op and keeps the undo snapshot.
        assertEquals(0, service.applyRulesToExisting())
        assertTrue(service.canUndo())

        // Undo restores the exact prior state.
        assertTrue(service.undoLastApply())

        val aUndone = screenshots.getById(a)!!
        assertNull(aUndone.folderId)
        assertNull(aUndone.category)
        assertFalse(aUndone.isFavorite)
        assertTrue(tags.tagsForScreenshot(a).isEmpty())

        val cUndone = screenshots.getById(c)!!
        assertNull(cUndone.folderId)
        assertNull(cUndone.category)
        assertTrue(tags.tagsForScreenshot(c).isEmpty())

        val bUndone = screenshots.getById(b)!!
        assertEquals(BuiltInFolders.ADDRESSES_ID, bUndone.folderId)

        // Snapshot consumed: a second undo does nothing.
        assertFalse(service.canUndo())
        assertFalse(service.undoLastApply())
    }
}
