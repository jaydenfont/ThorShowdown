package com.example.thorshowdown.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.logging.Logger

/**
 * [TeamStore] in DataStore, as one JSON value so the teams and the choices are saved together.
 * A handful of teams needs no database.
 */
class DataStoreTeamStore(
    private val dataStore: DataStore<Preferences>,
) : TeamStore {
    override suspend fun load(): SavedTeams {
        val stored = dataStore.data.first()[TEAMS_KEY] ?: return SavedTeams()
        return try {
            json.decodeFromString(SavedTeams.serializer(), stored)
        } catch (e: SerializationException) {
            startingWithNone(e)
        } catch (e: IllegalArgumentException) {
            startingWithNone(e)
        }
    }

    override suspend fun save(teams: SavedTeams) {
        dataStore.edit { it[TEAMS_KEY] = json.encodeToString(SavedTeams.serializer(), teams) }
    }

    /** Logs only what kind of exception it was: the parser's message quotes the teams. */
    private fun startingWithNone(cause: Exception): SavedTeams {
        logger.warning { "Saved teams are unreadable, starting with none: ${cause.javaClass.name}" }
        return SavedTeams()
    }

    private companion object {
        val logger: Logger = Logger.getLogger(DataStoreTeamStore::class.java.name)
        val TEAMS_KEY = stringPreferencesKey("teams")
        val json = Json { ignoreUnknownKeys = true }
    }
}
