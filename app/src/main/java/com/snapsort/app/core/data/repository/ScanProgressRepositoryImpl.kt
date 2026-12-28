package com.snapsort.app.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.model.ScanState
import com.snapsort.app.domain.repository.ScanProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scanProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scan_progress"
)

/**
 * DataStore-backed [ScanProgressRepository]. Separate preferences
 * file from user settings so scan state can be reset independently.
 * Stores counts/state only — never screenshot content.
 */
class ScanProgressRepositoryImpl(
    private val context: Context
) : ScanProgressRepository {

    private object Keys {
        val STATE = stringPreferencesKey("scan_state")
        val SCANNED_COUNT = intPreferencesKey("scanned_count")
        val TOTAL_COUNT = intPreferencesKey("total_count")
        val UPDATED_AT = longPreferencesKey("updated_at_millis")
    }

    override fun observeProgress(): Flow<ScanProgress> =
        context.scanProgressDataStore.data.map { prefs ->
            ScanProgress(
                state = ScanState.fromStored(prefs[Keys.STATE]),
                scannedCount = prefs[Keys.SCANNED_COUNT] ?: 0,
                totalCount = prefs[Keys.TOTAL_COUNT] ?: 0,
                updatedAtMillis = prefs[Keys.UPDATED_AT] ?: 0L
            )
        }

    override suspend fun setProgress(progress: ScanProgress) {
        context.scanProgressDataStore.edit { prefs ->
            prefs[Keys.STATE] = progress.state.name
            prefs[Keys.SCANNED_COUNT] = progress.scannedCount
            prefs[Keys.TOTAL_COUNT] = progress.totalCount
            prefs[Keys.UPDATED_AT] = progress.updatedAtMillis
        }
    }

    override suspend fun clear() {
        context.scanProgressDataStore.edit { prefs -> prefs.clear() }
    }
}
