package com.snapsort.app.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snapsort.app.domain.model.ReducedMotionMode
import com.snapsort.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val MAX_RECENT_SEARCHES = 10

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences"
)

/**
 * User preferences backed by DataStore. Only non-sensitive settings
 * are stored here; OCR text and screenshot metadata live in Room.
 */
class UserPreferencesRepository(
    private val context: Context
) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = stringPreferencesKey("reduced_motion")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MEDIA_PERMISSION_REQUESTED = booleanPreferencesKey("media_permission_requested")
        val CUSTOM_SCREENSHOT_FOLDERS = stringSetPreferencesKey("custom_screenshot_folders")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val OCR_FAILED_RECOVERY_DONE = booleanPreferencesKey("ocr_failed_recovery_done")
        val PRO_ACTIVE = booleanPreferencesKey("pro_active")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data
        .map { prefs -> ThemeMode.fromStored(prefs[Keys.THEME_MODE]) }

    val reducedMotionMode: Flow<ReducedMotionMode> = context.dataStore.data
        .map { prefs -> ReducedMotionMode.fromStored(prefs[Keys.REDUCED_MOTION]) }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.ONBOARDING_COMPLETED] ?: false }

    /** Whether scan-progress notifications are posted (default on). */
    val notificationsEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.NOTIFICATIONS_ENABLED] ?: true }

    /**
     * True once FAILED OCR rows have been reset for retry by the
     * one-time recovery pass (see OcrQueue). Guards against
     * re-resetting — and endlessly retrying poison images — on
     * every drain.
     */
    val ocrFailedRecoveryDone: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.OCR_FAILED_RECOVERY_DONE] ?: false }

    /** Last known Pro entitlement from Play Billing (re-verified on start). */
    val proActive: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.PRO_ACTIVE] ?: false }

    /** True once the photo-access dialog has been shown at least once. */
    val mediaPermissionRequested: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.MEDIA_PERMISSION_REQUESTED] ?: false }

    /**
     * Recent search queries, most recent first (max 10), stored
     * locally in DataStore. Newlines are the separator; queries
     * are single-line by construction.
     */
    val recentSearches: Flow<List<String>> = context.dataStore.data
        .map { prefs ->
            prefs[Keys.RECENT_SEARCHES]
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.take(MAX_RECENT_SEARCHES)
                ?: emptyList()
        }

    /** User-added screenshot folders (normalized, trailing slash). */
    val customScreenshotFolders: Flow<Set<String>> = context.dataStore.data
        .map { prefs -> prefs[Keys.CUSTOM_SCREENSHOT_FOLDERS] ?: emptySet() }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setReducedMotionMode(mode: ReducedMotionMode) {
        context.dataStore.edit { prefs -> prefs[Keys.REDUCED_MOTION] = mode.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setOcrFailedRecoveryDone(done: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.OCR_FAILED_RECOVERY_DONE] = done }
    }

    suspend fun setProActive(active: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.PRO_ACTIVE] = active }
    }

    suspend fun setMediaPermissionRequested(requested: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_PERMISSION_REQUESTED] = requested }
    }

    /** Moves [query] to the front of the recent-searches list. */
    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace("\n", " ").replace("\r", " ")
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            val updated = listOf(clean) +
                current.filterNot { it.equals(clean, ignoreCase = true) }
            prefs[Keys.RECENT_SEARCHES] = updated.take(MAX_RECENT_SEARCHES).joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { prefs -> prefs.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun addCustomScreenshotFolder(folder: String) {
        val normalized = normalizeScreenshotFolder(folder) ?: return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_SCREENSHOT_FOLDERS] ?: emptySet()
            prefs[Keys.CUSTOM_SCREENSHOT_FOLDERS] = current + normalized
        }
    }

    suspend fun removeCustomScreenshotFolder(folder: String) {
        val normalized = normalizeScreenshotFolder(folder) ?: return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_SCREENSHOT_FOLDERS] ?: emptySet()
            prefs[Keys.CUSTOM_SCREENSHOT_FOLDERS] = current - normalized
        }
    }
}

/**
 * Normalizes a folder path for storage and MediaStore matching:
 * relative to shared storage, forward slashes, trailing slash.
 * Returns null for blank input. Accepts both relative paths
 * ("Pictures/Screenshots") and absolute internal-storage paths
 * ("/storage/emulated/0/Pictures/Screenshots/").
 */
fun normalizeScreenshotFolder(raw: String): String? {
    var value = raw.trim().replace('\\', '/')
    if (value.isEmpty()) return null
    val internalRoot = "/storage/emulated/0/"
    if (value.startsWith(internalRoot)) {
        value = value.removePrefix(internalRoot)
    }
    value = value.trimStart('/')
    if (value.isEmpty()) return null
    if (!value.endsWith("/")) value += "/"
    return value
}
