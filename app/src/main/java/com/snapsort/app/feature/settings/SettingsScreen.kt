package com.snapsort.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.BuildConfig
import com.snapsort.app.R
import com.snapsort.app.domain.model.ReducedMotionMode
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.domain.model.ThemeMode

/** Settings screen: appearance and motion preferences. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenRules: () -> Unit,
    onOpenPaywall: () -> Unit,
    onOpenGallery: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detectedFolders by viewModel.detectedFolders.collectAsStateWithLifecycle()
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) viewModel.setNotificationsEnabled(false)
    }

    LaunchedEffect(Unit) { viewModel.refreshDetectedFolders() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCard(
                title = stringResource(R.string.settings_theme_title),
                description = stringResource(R.string.settings_theme_description)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                    }
                    RadioRow(
                        label = label,
                        selected = uiState.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) }
                    )
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_reduced_motion_title),
                description = stringResource(R.string.settings_reduced_motion_description)
            ) {
                ReducedMotionMode.entries.forEach { mode ->
                    val label = when (mode) {
                        ReducedMotionMode.SYSTEM -> stringResource(R.string.settings_reduced_motion_system)
                        ReducedMotionMode.ON -> stringResource(R.string.settings_reduced_motion_on)
                        ReducedMotionMode.OFF -> stringResource(R.string.settings_reduced_motion_off)
                    }
                    RadioRow(
                        label = label,
                        selected = uiState.reducedMotionMode == mode,
                        onClick = { viewModel.setReducedMotionMode(mode) }
                    )
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_features_title),
                description = stringResource(
                    if (uiState.isPro) {
                        R.string.settings_pro_active
                    } else {
                        R.string.settings_paywall_description
                    }
                )
            ) {
                OutlinedButton(
                    onClick = onOpenRules,
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.settings_rules_title))
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenPaywall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.settings_paywall_title))
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_folders_title),
                description = stringResource(R.string.settings_folders_description)
            ) {
                Text(
                    text = stringResource(R.string.settings_folders_detected),
                    style = MaterialTheme.typography.titleSmall
                )
                if (detectedFolders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_folders_none),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    detectedFolders.forEach { folder ->
                        Text(
                            text = folder,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = Spacing.Xs)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Spacing.Sm))
                Text(
                    text = stringResource(R.string.settings_folders_custom),
                    style = MaterialTheme.typography.titleSmall
                )
                uiState.customFolders.sorted().forEach { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = folder,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.removeCustomFolder(folder) },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(
                                    R.string.settings_folders_remove,
                                    folder
                                )
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showAddFolderDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.settings_folders_add_button))
                }
            }

            if (BuildConfig.DEBUG) {
                SettingsCard(
                    title = stringResource(R.string.settings_gallery_title),
                    description = stringResource(R.string.settings_gallery_description)
                ) {
                    OutlinedButton(
                        onClick = onOpenGallery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.settings_gallery_title))
                    }
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_notifications_title),
                description = stringResource(R.string.settings_notifications_description)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_notifications_title),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = uiState.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setNotificationsEnabled(enabled)
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            }
                        }
                    )
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_rescan_title),
                description = stringResource(R.string.settings_rescan_description)
            ) {
                OutlinedButton(
                    onClick = { viewModel.rescanLibrary() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.settings_rescan_button))
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_privacy_title),
                description = stringResource(R.string.settings_privacy_message)
            ) {
                OutlinedButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.settings_privacy_policy_button))
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_delete_title),
                description = stringResource(R.string.settings_delete_description)
            ) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(text = stringResource(R.string.settings_delete_button))
                }
            }
        }

        if (showAddFolderDialog) {
            AddFolderDialog(
                onDismiss = { showAddFolderDialog = false },
                onAdd = { path -> viewModel.addCustomFolder(path) }
            )
        }

        if (showPrivacyDialog) {
            AlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                title = { Text(text = stringResource(R.string.settings_privacy_title)) },
                text = {
                    Text(
                        text = stringResource(R.string.privacy_policy_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { showPrivacyDialog = false },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.settings_close))
                    }
                }
            )
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text(text = stringResource(R.string.settings_delete_confirm_title)) },
                text = { Text(text = stringResource(R.string.settings_delete_confirm_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            viewModel.deleteAllAppData()
                        },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(text = stringResource(R.string.settings_delete_button))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteConfirm = false },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun RadioRow(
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
private fun AddFolderDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var folderPath by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_folders_add_title)) },
        text = {
            OutlinedTextField(
                value = folderPath,
                onValueChange = { folderPath = it },
                label = { Text(text = stringResource(R.string.settings_folders_add_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(folderPath)
                    onDismiss()
                },
                enabled = folderPath.isNotBlank(),
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.common_add))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.common_cancel))
            }
        }
    )
}
