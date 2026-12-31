package com.snapsort.app.core.data.classify

import com.snapsort.app.domain.classify.RuleEngine
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleActionType
import com.snapsort.app.domain.model.RuleConditionType
import com.snapsort.app.domain.model.ScreenshotCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rule order and conflict semantics: rules evaluate in
 * (sortOrder, createdAtMillis, id) order; the first folder rule
 * wins a filing conflict, while tag and favorite actions from
 * every matching rule apply. User corrections never reach the
 * engine (callers skip those rows), so they always win.
 */
class RuleEngineTest {

    private fun rule(
        id: Long = 1L,
        name: String = "",
        keyword: String = "",
        folderId: Long? = null,
        category: String? = null,
        isEnabled: Boolean = true,
        sortOrder: Int = 0,
        createdAtMillis: Long = 0L,
        conditionType: RuleConditionType = RuleConditionType.TEXT_CONTAINS,
        amountThreshold: Double? = null,
        actionType: RuleActionType = RuleActionType.MOVE_TO_FOLDER,
        tagName: String? = null
    ): Rule = Rule(
        id = id,
        name = name,
        keyword = keyword,
        folderId = folderId,
        category = category,
        isEnabled = isEnabled,
        sortOrder = sortOrder,
        createdAtMillis = createdAtMillis,
        conditionType = conditionType,
        amountThreshold = amountThreshold,
        actionType = actionType,
        tagName = tagName
    )

    @Test
    fun folderConflictEarliestRuleWinsRegardlessOfInputOrder() {
        val late = rule(
            id = 2L, keyword = "coffee", folderId = 2L,
            category = "ADDRESS", sortOrder = 5
        )
        val early = rule(
            id = 1L, keyword = "coffee", folderId = 1L,
            category = "RECEIPT", sortOrder = 1
        )

        // Deliberately shuffled: priority comes from sortOrder.
        val outcome = RuleEngine.evaluate(
            rules = listOf(late, early),
            ocrText = "Coffee receipt",
            amounts = emptyList()
        )

        assertEquals(1L, outcome.folderId)
        assertEquals(ScreenshotCategory.RECEIPT, outcome.category)
        // The losing rule is still reported as matched.
        assertEquals(listOf(1L, 2L), outcome.matchedRuleIds)
    }

    @Test
    fun folderConflictTieBreaksByCreationTimeThenId() {
        val newer = rule(
            id = 9L, keyword = "x", folderId = 9L, sortOrder = 0, createdAtMillis = 200L
        )
        val older = rule(
            id = 3L, keyword = "x", folderId = 3L, sortOrder = 0, createdAtMillis = 100L
        )
        val outcome = RuleEngine.evaluate(listOf(newer, older), "x", emptyList())
        assertEquals(3L, outcome.folderId)
    }

    @Test
    fun tagAndFavoriteActionsFromAllMatchesApply() {
        val rules = listOf(
            rule(
                id = 1L, keyword = "coffee", folderId = 1L,
                category = "RECEIPT", sortOrder = 0
            ),
            rule(
                id = 2L, keyword = "coffee", sortOrder = 1,
                actionType = RuleActionType.ADD_TAG, tagName = "Drinks"
            ),
            rule(
                id = 3L, keyword = "receipt", sortOrder = 2,
                actionType = RuleActionType.ADD_TAG, tagName = "Work"
            ),
            rule(
                id = 4L, conditionType = RuleConditionType.AMOUNT_ABOVE,
                amountThreshold = 5000.0, sortOrder = 3,
                actionType = RuleActionType.SET_FAVORITE
            )
        )

        val outcome = RuleEngine.evaluate(
            rules = rules,
            ocrText = "Coffee receipt",
            amounts = listOf(6000.0)
        )

        assertEquals(1L, outcome.folderId)
        assertEquals(listOf("Drinks", "Work"), outcome.tagNames)
        assertTrue(outcome.favorite)
        assertEquals(listOf(1L, 2L, 3L, 4L), outcome.matchedRuleIds)
    }

    @Test
    fun disabledRulesNeverMatch() {
        val outcome = RuleEngine.evaluate(
            rules = listOf(
                rule(id = 1L, keyword = "coffee", folderId = 1L, isEnabled = false),
                rule(
                    id = 2L, keyword = "coffee", sortOrder = 1,
                    actionType = RuleActionType.ADD_TAG, tagName = "Drinks",
                    isEnabled = false
                )
            ),
            ocrText = "coffee",
            amounts = emptyList()
        )
        assertTrue(outcome.isEmpty)
    }

    @Test
    fun textContainsIsCaseInsensitiveAndBlankNeverMatches() {
        val rule = rule(keyword = "Boarding Pass", folderId = 7L)
        assertTrue(RuleEngine.matches(rule, "your BOARDING PASS is ready", emptyList()))
        assertFalse(RuleEngine.matches(rule, "boarding", emptyList()))

        val blank = rule(keyword = "  ", folderId = 7L)
        assertFalse(RuleEngine.matches(blank, "anything", emptyList()))
    }

    @Test
    fun amountAboveIsStrict() {
        val rule = rule(
            conditionType = RuleConditionType.AMOUNT_ABOVE,
            amountThreshold = 5000.0,
            actionType = RuleActionType.SET_FAVORITE
        )
        assertFalse(RuleEngine.matches(rule, "", listOf(5000.0)))
        assertFalse(RuleEngine.matches(rule, "", listOf(4999.99)))
        assertTrue(RuleEngine.matches(rule, "", listOf(5000.01)))
        assertTrue(RuleEngine.matches(rule, "", listOf(10.0, 9000.0)))
        assertFalse(RuleEngine.matches(rule, "", emptyList()))
    }

    @Test
    fun amountRuleWithoutThresholdNeverMatches() {
        val rule = rule(
            conditionType = RuleConditionType.AMOUNT_ABOVE,
            amountThreshold = null,
            actionType = RuleActionType.SET_FAVORITE
        )
        assertFalse(RuleEngine.matches(rule, "", listOf(999999.0)))
    }

    @Test
    fun duplicateTagNamesCollapseCaseInsensitively() {
        val outcome = RuleEngine.evaluate(
            rules = listOf(
                rule(
                    id = 1L, keyword = "a", actionType = RuleActionType.ADD_TAG,
                    tagName = "Travel"
                ),
                rule(
                    id = 2L, keyword = "a", sortOrder = 1,
                    actionType = RuleActionType.ADD_TAG, tagName = "travel"
                )
            ),
            ocrText = "a",
            amounts = emptyList()
        )
        assertEquals(listOf("Travel"), outcome.tagNames)
    }

    @Test
    fun categoryOnlyMoveStillProducesFolderOutcome() {
        // Legacy/by-category rules: no folderId, category key only.
        val outcome = RuleEngine.evaluate(
            rules = listOf(
                rule(id = 1L, keyword = "ticket", category = "CODE_TICKET")
            ),
            ocrText = "ticket",
            amounts = emptyList()
        )
        assertNull(outcome.folderId)
        assertEquals(ScreenshotCategory.CODE_TICKET, outcome.category)
        assertTrue(outcome.hasFolderOutcome)
    }

    @Test
    fun parseAmountReadsLeadingNumber() {
        assertEquals(5000.0, RuleEngine.parseAmount("5000 ETB")!!, 0.0)
        assertEquals(5000.0, RuleEngine.parseAmount("5,000 ETB")!!, 0.0)
        assertEquals(4250.50, RuleEngine.parseAmount("4250.50")!!, 0.0)
        assertEquals(1200.50, RuleEngine.parseAmount("1,200.50 USD")!!, 0.0)
        assertNull(RuleEngine.parseAmount("ETB 5000"))
        assertNull(RuleEngine.parseAmount(""))
    }
}
