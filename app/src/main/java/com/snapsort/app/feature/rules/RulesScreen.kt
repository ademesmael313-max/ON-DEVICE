package com.snapsort.app.feature.rules

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.R
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.PrimaryButton
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.TagChip
import com.snapsort.app.core.ui.theme.MotionTweens
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.core.ui.theme.isReducedMotion
import com.snapsort.app.core.ui.theme.staggeredEntrance
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleActionType
import com.snapsort.app.domain.model.RuleConditionType

/**
 * Auto-sort rules: priority-ordered rule list (enable, reorder,
 * tap to edit), a builder with live match preview, an
 * "apply to existing" action with undo, and save-time prompts.
 * Order of application — corrections, then rules, then the
 * built-in classifier — is enforced in the data layer; this
 * screen only edits rules and triggers sweeps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit = {},
    viewModel: RulesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val applyOfferMessage = stringResource(R.string.rules_apply_offer_message)
    val applyActionLabel = stringResource(R.string.rules_apply_action)
    val appliedMessagePattern = stringResource(R.string.rules_applied_message)
    val undoActionLabel = stringResource(R.string.rules_undo_action)
    val appliedNoneMessage = stringResource(R.string.rules_applied_none)
    val undoneMessage = stringResource(R.string.rules_undone_message)
    val deletedMessage = stringResource(R.string.rules_deleted_message)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                RulesEvent.OfferApplyToExisting -> {
                    val result = snackbarHostState.showSnackbar(
                        message = applyOfferMessage,
                        actionLabel = applyActionLabel,
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.applyToExisting()
                    }
                }
                is RulesEvent.Applied -> {
                    if (event.count > 0) {
                        val result = snackbarHostState.showSnackbar(
                            message = appliedMessagePattern.format(event.count),
                            actionLabel = undoActionLabel,
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.undoLastApply()
                        }
                    } else {
                        snackbarHostState.showSnackbar(
                            message = appliedNoneMessage
                        )
                    }
                }
                RulesEvent.Undone -> {
                    snackbarHostState.showSnackbar(
                        message = undoneMessage
                    )
                }
                RulesEvent.RuleDeleted -> {
                    snackbarHostState.showSnackbar(
                        message = deletedMessage
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.rules_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = Spacing.Screen),
            contentPadding = PaddingValues(vertical = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            item {
                Text(
                    text = stringResource(R.string.rules_intro),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (!isPro) {
                item {
                    ProUpsellBanner(onClick = onOpenPaywall)
                }
            }

            if (uiState.rules.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Rule,
                        iconContentDescription = stringResource(R.string.rules_title),
                        title = stringResource(R.string.rules_empty_title),
                        message = stringResource(R.string.rules_empty_message),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp)
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.rules_your_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            itemsIndexed(
                items = uiState.rules,
                key = { _, rule -> rule.id }
            ) { index, rule ->
                RuleRow(
                    rule = rule,
                    index = index,
                    conditionSummary = conditionSummary(rule),
                    actionSummary = actionSummary(rule, uiState.folders),
                    canMoveUp = index > 0,
                    canMoveDown = index < uiState.rules.lastIndex,
                    onEnabledChange = { enabled ->
                        if (!enabled || isPro) {
                            viewModel.setRuleEnabled(rule.id, enabled)
                        } else {
                            onOpenPaywall()
                        }
                    },
                    onMoveUp = { viewModel.moveRule(rule.id, -1) },
                    onMoveDown = { viewModel.moveRule(rule.id, 1) },
                    onEdit = { viewModel.startEdit(rule) },
                    modifier = Modifier.staggeredEntrance(index)
                )
            }

            if (uiState.rules.isNotEmpty()) {
                item {
                    Column {
                        PrimaryButton(
                            text = stringResource(R.string.rules_apply_existing),
                            onClick = {
                                if (isPro) {
                                    viewModel.applyToExisting()
                                } else {
                                    onOpenPaywall()
                                }
                            },
                            enabled = !uiState.isApplying &&
                                uiState.rules.any { it.isEnabled },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (uiState.canUndo) {
                            Spacer(modifier = Modifier.height(Spacing.Sm))
                            OutlinedButton(
                                onClick = viewModel::undoLastApply,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                            ) {
                                Text(text = stringResource(R.string.rules_undo_apply))
                            }
                        }
                    }
                }
            }

            item {
                RuleBuilderCard(
                    draft = uiState.draft,
                    folders = uiState.folders,
                    tagNames = uiState.tagNames,
                    isSaving = uiState.isSaving,
                    updateDraft = viewModel::updateDraft,
                    onSave = {
                        if (isPro) viewModel.saveDraft() else onOpenPaywall()
                    },
                    onCancelEdit = viewModel::startNew,
                    onDelete = { showDeleteConfirm = true }
                )
            }

            item {
                RuleCard(title = stringResource(R.string.rules_preview_title)) {
                    val preview = uiState.preview
                    Text(
                        text = when {
                            preview == null || preview.count == 0 ->
                                stringResource(R.string.rules_preview_none)
                            else -> stringResource(R.string.rules_preview_count, preview.count)
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    val previewItems = preview?.items.orEmpty()
                    if (previewItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(Spacing.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                        ) {
                            items(
                                items = previewItems,
                                key = { screenshot -> screenshot.id }
                            ) { screenshot ->
                                Box(modifier = Modifier.width(96.dp)) {
                                    ScreenshotCard(
                                        imageModel = screenshot.contentUri,
                                        contentDescription = screenshot.displayName
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(text = stringResource(R.string.rules_delete_confirm_title)) },
            text = { Text(text = stringResource(R.string.rules_delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteEditingRule()
                    }
                ) {
                    Text(text = stringResource(R.string.rules_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(text = stringResource(R.string.settings_close))
                }
            }
        )
    }
}

@Composable
private fun RuleRow(
    rule: Rule,
    index: Int,
    conditionSummary: String,
    actionSummary: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(Spacing.Lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "#${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(Spacing.Sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name.ifBlank { conditionSummary },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "$conditionSummary → $actionSummary",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = onEnabledChange
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.rules_move_up)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.rules_move_down)
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.rules_edit_rule)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleBuilderCard(
    draft: RuleDraft,
    folders: List<Folder>,
    tagNames: List<String>,
    isSaving: Boolean,
    updateDraft: ((RuleDraft) -> RuleDraft) -> Unit,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val reducedMotion = isReducedMotion
    val enter = if (reducedMotion) {
        fadeIn(MotionTweens.fade())
    } else {
        fadeIn(MotionTweens.standard()) + expandVertically(MotionTweens.standard())
    }
    val exit = if (reducedMotion) {
        fadeOut(MotionTweens.fade())
    } else {
        fadeOut(MotionTweens.standard()) + shrinkVertically(MotionTweens.standard())
    }

    RuleCard(
        title = stringResource(
            if (draft.editingId != null) {
                R.string.rules_edit_title
            } else {
                R.string.rules_new_title
            }
        )
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { value -> updateDraft { it.copy(name = value) } },
            label = { Text(text = stringResource(R.string.rules_name_label)) },
            placeholder = { Text(text = stringResource(R.string.rules_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(Spacing.Md))

        Text(
            text = stringResource(R.string.rules_condition_title),
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(modifier = Modifier.height(Spacing.Sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            FilterChip(
                selected = draft.conditionType == RuleConditionType.TEXT_CONTAINS,
                onClick = {
                    updateDraft { it.copy(conditionType = RuleConditionType.TEXT_CONTAINS) }
                },
                label = { Text(text = stringResource(R.string.rules_cond_text)) }
            )
            FilterChip(
                selected = draft.conditionType == RuleConditionType.AMOUNT_ABOVE,
                onClick = {
                    updateDraft { it.copy(conditionType = RuleConditionType.AMOUNT_ABOVE) }
                },
                label = { Text(text = stringResource(R.string.rules_cond_amount)) }
            )
        }
        Spacer(modifier = Modifier.height(Spacing.Sm))

        AnimatedVisibility(
            visible = draft.conditionType == RuleConditionType.TEXT_CONTAINS,
            enter = enter,
            exit = exit
        ) {
            OutlinedTextField(
                value = draft.keyword,
                onValueChange = { value -> updateDraft { it.copy(keyword = value) } },
                label = { Text(text = stringResource(R.string.rules_contains_label)) },
                placeholder = { Text(text = stringResource(R.string.rules_contains_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        AnimatedVisibility(
            visible = draft.conditionType == RuleConditionType.AMOUNT_ABOVE,
            enter = enter,
            exit = exit
        ) {
            OutlinedTextField(
                value = draft.amountThresholdText,
                onValueChange = { value ->
                    updateDraft { it.copy(amountThresholdText = value) }
                },
                label = { Text(text = stringResource(R.string.rules_amount_above_label)) },
                placeholder = { Text(text = stringResource(R.string.rules_amount_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(Spacing.Md))
        Text(
            text = stringResource(R.string.rules_action_title),
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(modifier = Modifier.height(Spacing.Sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            FilterChip(
                selected = draft.actionType == RuleActionType.MOVE_TO_FOLDER,
                onClick = {
                    updateDraft { it.copy(actionType = RuleActionType.MOVE_TO_FOLDER) }
                },
                label = { Text(text = stringResource(R.string.rules_act_move)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = draft.actionType == RuleActionType.ADD_TAG,
                onClick = {
                    updateDraft { it.copy(actionType = RuleActionType.ADD_TAG) }
                },
                label = { Text(text = stringResource(R.string.rules_act_tag)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = draft.actionType == RuleActionType.SET_FAVORITE,
                onClick = {
                    updateDraft { it.copy(actionType = RuleActionType.SET_FAVORITE) }
                },
                label = { Text(text = stringResource(R.string.rules_act_favorite)) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(Spacing.Sm))

        AnimatedVisibility(
            visible = draft.actionType == RuleActionType.MOVE_TO_FOLDER,
            enter = enter,
            exit = exit
        ) {
            Column {
                Text(
                    text = stringResource(R.string.rules_folder_title),
                    style = MaterialTheme.typography.labelLarge
                )
                val pickableFolders = folders.filter {
                    it.id != BuiltInFolders.NEEDS_REVIEW_ID
                }
                if (pickableFolders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.rules_no_folders),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    pickableFolders.forEach { folder ->
                        ChoiceRow(
                            label = folder.name,
                            selected = draft.folderId == folder.id
                        ) {
                            updateDraft { it.copy(folderId = folder.id) }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = draft.actionType == RuleActionType.ADD_TAG,
            enter = enter,
            exit = exit
        ) {
            Column {
                OutlinedTextField(
                    value = draft.tagName,
                    onValueChange = { value -> updateDraft { it.copy(tagName = value) } },
                    label = { Text(text = stringResource(R.string.rules_tag_label)) },
                    placeholder = { Text(text = stringResource(R.string.rules_tag_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (tagNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(Spacing.Sm))
                    Text(
                        text = stringResource(R.string.rules_existing_tags),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(Spacing.Sm))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                    ) {
                        items(items = tagNames, key = { name -> name }) { name ->
                            TagChip(
                                label = name,
                                color = Color(0xFF6D28D9),
                                selected = draft.tagName.equals(name, ignoreCase = true),
                                onClick = { updateDraft { it.copy(tagName = name) } }
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = draft.actionType == RuleActionType.SET_FAVORITE,
            enter = enter,
            exit = exit
        ) {
            Text(
                text = stringResource(R.string.rules_favorite_hint),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(Spacing.Md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.rules_enabled_label),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = draft.isEnabled,
                onCheckedChange = { checked ->
                    updateDraft { it.copy(isEnabled = checked) }
                }
            )
        }
        Spacer(modifier = Modifier.height(Spacing.Md))

        PrimaryButton(
            text = stringResource(R.string.rules_save),
            onClick = onSave,
            enabled = draft.isValid && !isSaving,
            modifier = Modifier.fillMaxWidth()
        )

        if (draft.editingId != null) {
            Spacer(modifier = Modifier.height(Spacing.Sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onCancelEdit) {
                    Text(text = stringResource(R.string.rules_cancel_edit))
                }
                TextButton(onClick = onDelete) {
                    Text(
                        text = stringResource(R.string.rules_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ProUpsellBanner(onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.Lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = stringResource(R.string.paywall_title),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.sizeIn(minWidth = 32.dp, minHeight = 32.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.Md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.paywall_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.pro_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Spacer(modifier = Modifier.height(Spacing.Md))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.paywall_open))
            }
        }
    }
}

@Composable
private fun RuleCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.Lg)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(Spacing.Sm))
            content()
        }
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null // handled by the row for a 48dp target
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun conditionSummary(rule: Rule): String = when (rule.conditionType) {
    RuleConditionType.TEXT_CONTAINS ->
        stringResource(R.string.rules_cond_contains_summary, rule.keyword)
    RuleConditionType.AMOUNT_ABOVE ->
        stringResource(R.string.rules_cond_amount_summary, formatAmount(rule.amountThreshold))
}

@Composable
private fun actionSummary(rule: Rule, folders: List<Folder>): String = when (rule.actionType) {
    RuleActionType.MOVE_TO_FOLDER -> {
        val folderName = folders.firstOrNull { it.id == rule.folderId }?.name
            ?: rule.category
            ?: ""
        stringResource(R.string.rules_act_move_summary, folderName)
    }
    RuleActionType.ADD_TAG ->
        stringResource(R.string.rules_act_tag_summary, rule.tagName.orEmpty())
    RuleActionType.SET_FAVORITE ->
        stringResource(R.string.rules_act_favorite_summary)
}

private fun formatAmount(value: Double?): String =
    value?.let {
        if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
    } ?: ""
