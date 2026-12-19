package com.example.thorshowdown.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreFormatPreferencesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.preferences() =
        DataStoreFormatPreferences(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve(STORE_FILE) },
        )

    @Test
    fun DataStoreFormatPreferences_NothingSaved_HasNoRecentFormats() =
        runTest {
            val preferences = preferences()

            val recent = preferences.recentFormatIds()

            assertEquals(emptyList<String>(), recent)
        }

    @Test
    fun DataStoreFormatPreferences_SaveThenLoad_ReturnsTheIdsInOrder() =
        runTest {
            val preferences = preferences()

            preferences.saveRecentFormatIds(RECENT)

            assertEquals(RECENT, preferences.recentFormatIds())
        }

    @Test
    fun DataStoreFormatPreferences_SaveTwice_KeepsOnlyTheLatest() =
        runTest {
            val preferences = preferences()
            preferences.saveRecentFormatIds(RECENT)

            preferences.saveRecentFormatIds(LATER)

            assertEquals(LATER, preferences.recentFormatIds())
        }

    private companion object {
        const val STORE_FILE = "formats.preferences_pb"
        val RECENT = listOf("gen9unratedrandombattle", "gen9randombattle")
        val LATER = listOf("gen9randombattleblitz")
    }
}
