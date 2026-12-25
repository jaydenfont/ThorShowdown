package com.example.thorshowdown.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.thorshowdown.showdown.fakes.LogCapture
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreTeamStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve(STORE_FILE) }

    @Test
    fun DataStoreTeamStore_NothingSaved_HasNoTeams() =
        runTest {
            val store = DataStoreTeamStore(dataStore())

            val teams = store.load()

            assertEquals(SavedTeams(), teams)
        }

    @Test
    fun DataStoreTeamStore_SaveThenLoad_ReturnsTheTeamsAndChoices() =
        runTest {
            val store = DataStoreTeamStore(dataStore())

            store.save(TEAMS)

            assertEquals(TEAMS, store.load())
        }

    @Test
    fun DataStoreTeamStore_UnreadableData_HasNoTeams() =
        runTest {
            val dataStore = dataStore()
            dataStore.edit { it[stringPreferencesKey(TEAMS_KEY)] = "not json" }
            val store = DataStoreTeamStore(dataStore)

            val teams = store.load()

            assertEquals(SavedTeams(), teams)
        }

    @Test
    fun DataStoreTeamStore_BrokenJson_LogsNoPartOfIt() {
        val logs = LogCapture(DataStoreTeamStore::class.java.name)

        logs.use {
            runTest {
                val dataStore = dataStore()
                dataStore.edit { it[stringPreferencesKey(TEAMS_KEY)] = """{"teams":[{"name":"SecretTeam","text":SecretNickname}]}""" }

                assertEquals(SavedTeams(), DataStoreTeamStore(dataStore).load())
            }
        }

        assertEquals(1, logs.messages.size)
        assertTrue(logs.messages.single(), listOf("SecretTeam", "SecretNickname", "{").none { it in logs.messages.single() })
    }

    private companion object {
        const val STORE_FILE = "teams.preferences_pb"
        const val TEAMS_KEY = "teams"
        val RAIN = SavedTeam("team-1", "Rain", "gen9ou", "Pelipper @ Damp Rock\n- Hurricane")
        val SUN = SavedTeam("team-2", "Sun", "gen9ou", "Torkoal @ Heat Rock")
        val TEAMS = SavedTeams(teams = listOf(RAIN, SUN), chosenByFormat = mapOf("gen9ou" to SUN.id))
    }
}
