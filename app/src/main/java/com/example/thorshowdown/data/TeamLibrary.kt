package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedTeam
import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.teams.PackedTeam
import com.example.thorshowdown.teams.PokemonSet
import com.example.thorshowdown.teams.TeamImportError
import com.example.thorshowdown.teams.TeamImporter
import com.example.thorshowdown.teams.TeamParseResult
import com.example.thorshowdown.teams.TeamParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.logging.Logger

/** What came of importing a team. */
sealed interface TeamImportResult {
    data class Imported(
        val team: SavedTeam,
    ) : TeamImportResult

    data class Failed(
        val error: TeamImportError,
    ) : TeamImportResult

    /** The format isn't catalogued or uses preset teams, so a team for it would never be used. */
    data object FormatTakesNoTeam : TeamImportResult
}

/**
 * The user's saved teams, one ladder format each, and the team chosen for each format. Imports go
 * through [importer]; saved teams are read back with [storedText] and packed when a search needs one.
 * Changes are saved through [local] in order, one at a time.
 */
class TeamLibrary(
    private val local: LocalDataSource,
    private val importer: TeamImporter,
    private val storedText: TeamParser,
    private val newTeamId: () -> String,
) {
    private val _state = MutableStateFlow(SavedTeams())
    val state: StateFlow<SavedTeams> = _state.asStateFlow()

    private val changes = Mutex()

    /** Reads the saved teams. */
    suspend fun load() = changes.withLock { _state.value = local.savedTeams() }

    /** Imports [input] (export text or a pokepast.es link) as a team for [formatId], saves it and chooses it. */
    suspend fun import(
        input: String,
        formatId: String,
    ): TeamImportResult =
        when (val result = importer.import(input)) {
            is TeamParseResult.Failed -> TeamImportResult.Failed(result.error)
            is TeamParseResult.Parsed -> {
                val team = SavedTeam(newTeamId(), nameOf(result), formatId, result.text)
                change { SavedTeams(listOf(team) + it.teams, it.chosenByFormat + (formatId to team.id)) }
                TeamImportResult.Imported(team)
            }
        }

    /** Uses team [teamId] for its format from now on. Ignored if there's no such team. */
    suspend fun choose(teamId: String) =
        change { saved ->
            val team = saved.teams.firstOrNull { it.id == teamId }
            if (team == null) {
                logger.warning { "Ignoring choice of team '$teamId': no such team" }
                saved
            } else {
                saved.copy(chosenByFormat = saved.chosenByFormat + (team.formatId to team.id))
            }
        }

    /** Deletes team [teamId], and its format's choice if it was chosen. */
    suspend fun delete(teamId: String) =
        change { saved ->
            SavedTeams(saved.teams.filterNot { it.id == teamId }, saved.chosenByFormat.filterValues { it != teamId })
        }

    /** The team for [formatId], packed for `/utm`; null if it has none or its text can't be read. */
    fun packedTeamFor(formatId: String): String? {
        val team = _state.value.chosenFor(formatId) ?: return null
        return when (val result = storedText.parse(team.text)) {
            is TeamParseResult.Parsed -> PackedTeam.pack(result.sets)
            is TeamParseResult.Failed -> {
                logger.warning { "Saved team '${team.id}' can't be read: ${result.error}" }
                null
            }
        }
    }

    private suspend fun change(update: (SavedTeams) -> SavedTeams) =
        changes.withLock {
            val updated = update(_state.value)
            _state.value = updated
            local.saveTeams(updated)
        }

    /** The paste's title, or else the team's species. */
    private fun nameOf(result: TeamParseResult.Parsed): String =
        result.title ?: result.sets.joinToString(NAME_SEPARATOR, transform = PokemonSet::species)

    private companion object {
        val logger: Logger = Logger.getLogger(TeamLibrary::class.java.name)
        const val NAME_SEPARATOR = ", "
    }
}
