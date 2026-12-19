package com.example.thorshowdown.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

/**
 * [FormatPreferences] in DataStore, as one comma-separated string so the order is kept.
 * Format IDs are lowercase letters and digits only, so they never contain the separator.
 */
class DataStoreFormatPreferences(
    private val dataStore: DataStore<Preferences>,
) : FormatPreferences {
    override suspend fun recentFormatIds(): List<String> =
        dataStore.data
            .first()[RECENT_KEY]
            ?.split(SEPARATOR)
            ?.filter { it.isNotEmpty() }
            .orEmpty()

    override suspend fun saveRecentFormatIds(ids: List<String>) {
        dataStore.edit { it[RECENT_KEY] = ids.joinToString(SEPARATOR) }
    }

    private companion object {
        val RECENT_KEY = stringPreferencesKey("recent_format_ids")
        const val SEPARATOR = ","
    }
}
