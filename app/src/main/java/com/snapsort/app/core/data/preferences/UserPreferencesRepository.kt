package com.snapsort.app.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snapsort.app.domain.model.ReducedMotionMode
import com.snapsort.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data
        .map { prefs -> ThemeMode.fromStored(prefs[Keys.THEME_MODE]) }

    val reducedMotionMode: Flow<ReducedMotionMode> = context.dataStore.data
        .map { prefs -> ReducedMotionMode.fromStored(prefs[Keys.REDUCED_MOTION]) }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.ONBOARDING_COMPLETED] ?: false }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setReducedMotionMode(mode: ReducedMotionMode) {
        context.dataStore.edit { prefs -> prefs[Keys.REDUCED_MOTION] = mode.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
