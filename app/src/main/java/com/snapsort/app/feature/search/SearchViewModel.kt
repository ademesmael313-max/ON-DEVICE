package com.snapsort.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.SearchHit
import com.snapsort.app.domain.model.ScreenshotCategory
import com.snapsort.app.domain.model.Tag
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.TagRepository
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/** Single-select category filter (NEEDS_REVIEW is a filing state, not a category). */
enum class SearchCategoryFilter {
    ALL, RECEIPT, MONEY_TRANSFER, ADDRESS, NOTE, CHAT, CODE_TICKET, OTHER, NEEDS_REVIEW;

    val categoryName: String?
        get() = when (this) {
            ALL, NEEDS_REVIEW -> null
            else -> ScreenshotCategory.valueOf(name).name
        }
}

/** Preset date-range filters (millis bounds computed in the VM). */
enum class SearchDateFilter {
    ANY, TODAY, LAST_7_DAYS, LAST_30_DAYS
}

private data class SearchRequest(
    val query: String,
    val category: SearchCategoryFilter,
    val date: SearchDateFilter,
    val tagId: Long?,
    val hasAmountOnly: Boolean
)

/**
 * Search ViewModel.
 *
 * Typing is debounced (180ms) and each settled (query, filters)
 * combination drives a **paged FTS** stream (`cachedIn`, so
 * rotation keeps the loaded pages). The FTS MATCH expression is
 * sanitized + prefix-quoted in the repository, so operators in
 * the query can never break it. FTS5 over the local index answers
 * in single-digit milliseconds at 5,000 rows — well under the
 * 200ms budget on mid-range phones; the debounce only guards
 * against per-keystroke query churn.
 *
 * Recent searches are recorded when a search is submitted or a
 * result opened (not per keystroke), deduped and capped in
 * DataStore.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    screenshotRepository: ScreenshotRepository,
    tagRepository: TagRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val categoryFlow = MutableStateFlow(SearchCategoryFilter.ALL)
    private val dateFlow = MutableStateFlow(SearchDateFilter.ANY)
    private val tagFlow = MutableStateFlow<Long?>(null)
    private val hasAmountFlow = MutableStateFlow(false)

    val query: StateFlow<String> = queryFlow
    val categoryFilter: StateFlow<SearchCategoryFilter> = categoryFlow
    val dateFilter: StateFlow<SearchDateFilter> = dateFlow
    val tagFilter: StateFlow<Long?> = tagFlow
    val hasAmountOnly: StateFlow<Boolean> = hasAmountFlow

    val tags: StateFlow<List<Tag>> =
        tagRepository.observeAll()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val recentSearches: StateFlow<List<String>> =
        userPreferencesRepository.recentSearches
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val results: StateFlow<PagingData<SearchHit>> =
        combine(
            queryFlow.debounce(DEBOUNCE_MS).distinctUntilChanged(),
            categoryFlow,
            dateFlow,
            tagFlow,
            hasAmountFlow
        ) { query, category, date, tagId, hasAmount ->
            SearchRequest(query, category, date, tagId, hasAmount)
        }.flatMapLatest { request ->
            val (fromMillis, toMillis) = dateBounds(request.date)
            screenshotRepository.searchPaging(
                query = request.query,
                category = request.category.categoryName,
                needsReviewOnly = request.category == SearchCategoryFilter.NEEDS_REVIEW,
                dateFromMillis = fromMillis,
                dateToMillis = toMillis,
                tagId = request.tagId,
                hasAmountOnly = request.hasAmountOnly
            )
        }.catch { emit(PagingData.empty()) }
            .cachedIn(viewModelScope)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = PagingData.empty()
            )

    fun onQueryChange(query: String) {
        queryFlow.update { query }
    }

    fun setCategoryFilter(filter: SearchCategoryFilter) {
        categoryFlow.update { filter }
    }

    fun setDateFilter(filter: SearchDateFilter) {
        dateFlow.update { filter }
    }

    fun setTagFilter(tagId: Long?) {
        tagFlow.update { if (it == tagId) null else tagId }
    }

    fun setHasAmountOnly(enabled: Boolean) {
        hasAmountFlow.update { enabled }
    }

    /** Records the current query (submit / result tap), most-recent-first. */
    fun recordRecentSearch() {
        val query = queryFlow.value.trim()
        if (query.isEmpty()) return
        viewModelScope.launch {
            userPreferencesRepository.addRecentSearch(query)
        }
    }

    fun useRecentSearch(query: String) {
        queryFlow.update { query }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            userPreferencesRepository.clearRecentSearches()
        }
    }

    private fun dateBounds(filter: SearchDateFilter): Pair<Long?, Long?> {
        val now = System.currentTimeMillis()
        return when (filter) {
            SearchDateFilter.ANY -> null to null
            SearchDateFilter.TODAY -> {
                val start = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                start to (now + 1)
            }
            SearchDateFilter.LAST_7_DAYS -> (now - 7L * DAY_MS) to (now + 1)
            SearchDateFilter.LAST_30_DAYS -> (now - 30L * DAY_MS) to (now + 1)
        }
    }

    companion object {
        const val DEBOUNCE_MS = 180L
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
