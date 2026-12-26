package com.example.thorshowdown.data.local

import kotlinx.serialization.Serializable

/** A team the user imported: its export [text], kept as imported, for ladder format [formatId]. */
@Serializable
data class SavedTeam(
    val id: String,
    val name: String,
    val formatId: String,
    val text: String,
)

/**
 * Every saved team, newest first, and the team last chosen for each format ([chosenByFormat]: format
 * ID → team ID).
 */
@Serializable
data class SavedTeams(
    val teams: List<SavedTeam> = emptyList(),
    val chosenByFormat: Map<String, String> = emptyMap(),
) {
    /** The teams for format [formatId], newest first. */
    fun teamsFor(formatId: String): List<SavedTeam> = teams.filter { it.formatId == formatId }

    /** The team chosen for [formatId]; without a choice, its newest team; null if it has none. */
    fun chosenFor(formatId: String): SavedTeam? {
        val forFormat = teamsFor(formatId)
        return forFormat.firstOrNull { it.id == chosenByFormat[formatId] } ?: forFormat.firstOrNull()
    }
}

/**
 * Persists the saved teams. They're sent to the server only when a search starts. Every function throws
 * [java.io.IOException] when storage fails, and nothing else.
 */
interface TeamStore {
    /** The saved teams; empty if none were saved or they can't be read. */
    suspend fun load(): SavedTeams

    /** Replaces what's saved with [teams]. */
    suspend fun save(teams: SavedTeams)
}
