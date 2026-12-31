package com.snapsort.app.feature.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.core.data.rules.RuleApplicationService
import com.snapsort.app.core.data.rules.RulesPreview
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleActionType
import com.snapsort.app.domain.model.RuleConditionType
import com.snapsort.app.domain.repository.BillingRepository
import com.snapsort.app.domain.repository.FolderRepository
import com.snapsort.app.domain.repository.RuleRepository
import com.snapsort.app.domain.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Editable rule form state (builder). Blank amounts parse to null. */
data class RuleDraft(
    val editingId: Long? = null,
    val name: String = "",
    val conditionType: RuleConditionType = RuleConditionType.TEXT_CONTAINS,
    val keyword: String = "",
    val amountThresholdText: String = "",
    val actionType: RuleActionType = RuleActionType.MOVE_TO_FOLDER,
    val folderId: Long? = null,
    val tagName: String = "",
    val isEnabled: Boolean = true
) {
    val amountThreshold: Double?
        get() = amountThresholdText.replace(",", "").trim().toDoubleOrNull()

    val isValid: Boolean
        get() {
            val conditionOk = when (conditionType) {
                RuleConditionType.TEXT_CONTAINS -> keyword.isNotBlank()
                RuleConditionType.AMOUNT_ABOVE ->
                    amountThreshold?.let { it >= 0 } == true
            }
            val actionOk = when (actionType) {
                RuleActionType.MOVE_TO_FOLDER -> folderId != null
                RuleActionType.ADD_TAG -> tagName.isNotBlank()
                RuleActionType.SET_FAVORITE -> true
            }
            return conditionOk && actionOk
        }

    /** Sensible default folder (first non-Needs-review) until picked. */
    fun withDefaultFolder(folders: List<Folder>): RuleDraft =
        if (folderId == null) {
            copy(
                folderId = folders.firstOrNull {
                    it.id != BuiltInFolders.NEEDS_REVIEW_ID
                }?.id
            )
        } else {
            this
        }
}

/** One-shot UI events (snackbar offers/actions). */
sealed interface RulesEvent {
    data object OfferApplyToExisting : RulesEvent
    data class Applied(val count: Int) : RulesEvent
    data object Undone : RulesEvent
    data object RuleDeleted : RulesEvent
}

data class RulesUiState(
    val rules: List<Rule> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tagNames: List<String> = emptyList(),
    val draft: RuleDraft = RuleDraft(),
    val preview: RulesPreview? = null,
    val isSaving: Boolean = false,
    val isApplying: Boolean = false,
    val canUndo: Boolean = false
)

/**
 * Rules screen state holder: rule list (enable/reorder/delete),
 * the builder draft with live preview, save-time "apply to
 * existing" offer, and apply/undo orchestration. All rule
 * evaluation itself lives in RuleEngine/RuleApplicationService.
 */
@HiltViewModel
class RulesViewModel @Inject constructor(
    private val ruleRepository: RuleRepository,
    private val ruleApplicationService: RuleApplicationService,
    private val folderRepository: FolderRepository,
    private val tagRepository: TagRepository,
    private val billingRepository: BillingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RulesUiState())
    val uiState: StateFlow<RulesUiState> = _uiState.asStateFlow()

    /** Pro entitlement: gates saving/enabling rules (data is kept when Pro lapses). */
    val isPro: StateFlow<Boolean> = billingRepository.state
        .map { it.isPro }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _events = MutableSharedFlow<RulesEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<RulesEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            ruleRepository.observeAll().collect { rules ->
                _uiState.update { it.copy(rules = rules) }
            }
        }
        viewModelScope.launch {
            folderRepository.observeAll().collect { folders ->
                _uiState.update { state ->
                    state.copy(
                        folders = folders,
                        draft = state.draft.withDefaultFolder(folders)
                    )
                }
            }
        }
        viewModelScope.launch {
            tagRepository.observeAll().collect { tags ->
                _uiState.update { it.copy(tagNames = tags.map { tag -> tag.name }) }
            }
        }
        // Live preview follows the draft; collectLatest cancels the
        // in-flight query whenever the form changes again.
        viewModelScope.launch {
            _uiState.map { it.draft }
                .distinctUntilChanged()
                .collectLatest { draft ->
                    val preview = try {
                        ruleApplicationService.preview(
                            conditionType = draft.conditionType,
                            keyword = draft.keyword,
                            amountThreshold = draft.amountThreshold
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    _uiState.update { state ->
                        if (state.draft == draft) state.copy(preview = preview) else state
                    }
                }
        }
    }

    fun updateDraft(transform: (RuleDraft) -> RuleDraft) {
        _uiState.update { it.copy(draft = transform(it.draft)) }
    }

    fun startNew() {
        _uiState.update { state ->
            state.copy(draft = RuleDraft().withDefaultFolder(state.folders))
        }
    }

    fun startEdit(rule: Rule) {
        val draft = RuleDraft(
            editingId = rule.id,
            name = rule.name,
            conditionType = rule.conditionType,
            keyword = rule.keyword,
            amountThresholdText = rule.amountThreshold?.let { formatAmount(it) } ?: "",
            actionType = rule.actionType,
            folderId = rule.folderId,
            tagName = rule.tagName.orEmpty(),
            isEnabled = rule.isEnabled
        )
        _uiState.update { it.copy(draft = draft) }
    }

    fun saveDraft() {
        val state = _uiState.value
        val draft = state.draft
        if (!draft.isValid || state.isSaving) return
        viewModelScope.launch {
            if (!billingRepository.currentIsPro()) return@launch
            _uiState.update { it.copy(isSaving = true) }
            try {
                val existing = draft.editingId?.let { id ->
                    state.rules.firstOrNull { it.id == id }
                }
                val rule = Rule(
                    id = draft.editingId ?: 0L,
                    name = draft.name.trim().ifBlank { draft.suggestedName() },
                    keyword = if (draft.conditionType == RuleConditionType.TEXT_CONTAINS) {
                        draft.keyword.trim()
                    } else {
                        ""
                    },
                    folderId = if (draft.actionType == RuleActionType.MOVE_TO_FOLDER) {
                        draft.folderId
                    } else {
                        null
                    },
                    category = if (draft.actionType == RuleActionType.MOVE_TO_FOLDER) {
                        draft.folderId?.let {
                            BuiltInFolders.categoryForFolderId(it)?.name
                        }
                    } else {
                        null
                    },
                    isEnabled = draft.isEnabled,
                    sortOrder = existing?.sortOrder
                        ?: ((state.rules.maxOfOrNull { it.sortOrder } ?: -1) + 1),
                    createdAtMillis = existing?.createdAtMillis
                        ?: System.currentTimeMillis(),
                    conditionType = draft.conditionType,
                    amountThreshold = if (draft.conditionType == RuleConditionType.AMOUNT_ABOVE) {
                        draft.amountThreshold
                    } else {
                        null
                    },
                    actionType = draft.actionType,
                    tagName = if (draft.actionType == RuleActionType.ADD_TAG) {
                        draft.tagName.trim()
                    } else {
                        null
                    }
                )
                ruleRepository.upsert(rule)
                startNew()
                _events.emit(RulesEvent.OfferApplyToExisting)
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun deleteEditingRule() {
        val id = _uiState.value.draft.editingId ?: return
        viewModelScope.launch {
            ruleRepository.delete(id)
            startNew()
            _events.emit(RulesEvent.RuleDeleted)
        }
    }

    fun setRuleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            // Enabling is Pro; disabling stays available so users
            // can always manage their own rules.
            if (enabled && !billingRepository.currentIsPro()) return@launch
            ruleRepository.setEnabled(id, enabled)
            if (enabled) {
                _events.emit(RulesEvent.OfferApplyToExisting)
            }
        }
    }

    fun moveRule(id: Long, shift: Int) {
        val rules = _uiState.value.rules
        val index = rules.indexOfFirst { it.id == id }
        val target = index + shift
        if (index < 0 || target !in rules.indices) return
        val reordered = rules.toMutableList().apply {
            val item = removeAt(index)
            add(target, item)
        }
        viewModelScope.launch {
            ruleRepository.reorder(reordered.map { it.id })
        }
    }

    fun applyToExisting() {
        if (_uiState.value.isApplying) return
        viewModelScope.launch {
            if (!billingRepository.currentIsPro()) return@launch
            _uiState.update { it.copy(isApplying = true) }
            val count = try {
                ruleApplicationService.applyRulesToExisting()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                0
            }
            _uiState.update {
                it.copy(isApplying = false, canUndo = ruleApplicationService.canUndo())
            }
            _events.emit(RulesEvent.Applied(count))
        }
    }

    fun undoLastApply() {
        viewModelScope.launch {
            val undone = try {
                ruleApplicationService.undoLastApply()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            _uiState.update {
                it.copy(canUndo = ruleApplicationService.canUndo())
            }
            if (undone) {
                _events.emit(RulesEvent.Undone)
            }
        }
    }

    private fun RuleDraft.suggestedName(): String = when (conditionType) {
        RuleConditionType.TEXT_CONTAINS -> keyword.trim().take(28).ifBlank { "Rule" }
        RuleConditionType.AMOUNT_ABOVE -> "Amount above ${amountThresholdText.trim()}"
    }

    private fun formatAmount(value: Double): String =
        if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            value.toString()
        }
}
