package com.servicescout.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Profile → Appearance. System follows the phone's light / dark setting. */
enum class AppearanceMode { Light, Dark, System }

/** Kept on the phone (not the account), and not cleared on log out. */
@Singleton
class AppearanceRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val APPEARANCE = stringPreferencesKey("appearance_mode")

    val mode: Flow<AppearanceMode> = dataStore.data.map { preferences ->
        preferences[APPEARANCE]?.let { saved -> AppearanceMode.entries.firstOrNull { it.name == saved } } ?: AppearanceMode.System
    }

    suspend fun setMode(mode: AppearanceMode) {
        dataStore.edit { preferences ->
            preferences[APPEARANCE] = mode.name
        }
    }
}
