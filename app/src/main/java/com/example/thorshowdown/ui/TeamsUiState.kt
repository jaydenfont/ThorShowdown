package com.example.thorshowdown.ui

import com.example.thorshowdown.data.FormatSupport
import com.example.thorshowdown.data.FormatsState
import com.example.thorshowdown.data.local.SavedTeam
import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.data.support
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.teams.TeamImportError

/** A saved team as the pickers show it. */
data class TeamOption(
    val id: String,
    val name: String,
) {
    companion object {
        fun from(team: SavedTeam) = TeamOption(team.id, team.name)
    }
}

/**
 * The menu's team row, for a picked format players bring their own team to: the team a search would
 * use ([chosen], null when the format has none yet) and the format's other [options].
 */
data class TeamChoiceUiState(
    val chosen: TeamOption?,
    val options: List<TeamOption>,
) {
    companion object {
        /** Null when nothing is picked yet or the format gives teams out, so no team is needed. */
        fun from(
            format: FormatInfo?,
            teams: SavedTeams,
        ): TeamChoiceUiState? {
            if (format == null || format.presetTeam) return null
            return TeamChoiceUiState(teams.chosenFor(format.id)?.let(TeamOption::from), teams.teamsFor(format.id).map(TeamOption::from))
        }
    }
}

/** The Teams screen: every saved team, newest first, and the import dialog when it's open. */
data class TeamsUiState(
    val teams: List<TeamRowUi>,
    val import: TeamImportUiState?,
) {
    companion object {
        fun from(
            teams: SavedTeams,
            formats: FormatsState,
            draft: TeamImportDraft?,
        ): TeamsUiState {
            val catalogue = formats.formats.orEmpty()
            val formatNames = catalogue.associate { it.id to it.name }
            val rows = teams.teams.map { TeamRowUi(it.id, it.name, formatNames[it.formatId] ?: it.formatId, it.text) }
            return TeamsUiState(rows, draft?.let { TeamImportUiState.from(it, formats) })
        }
    }
}

/** One saved team in the Teams list: its [formatName] and its export [text] for the read-only view. */
data class TeamRowUi(
    val id: String,
    val name: String,
    val formatName: String,
    val text: String,
)

/** What the import dialog holds besides the catalogue: the format the user chose for it, and progress. */
data class TeamImportDraft(
    val formatId: String? = null,
    val importing: Boolean = false,
    val error: TeamImportError? = null,
)

/**
 * The import dialog. [format] is what the team is imported for (null while the catalogue loads):
 * the one chosen here, else the menu's pick if it takes a team, else the first format that does.
 * [formats] are the playable formats that take one.
 */
data class TeamImportUiState(
    val format: FormatOption?,
    val formats: FormatPickerUiState,
    val importing: Boolean = false,
    val error: TeamImportError? = null,
) {
    companion object {
        fun from(
            draft: TeamImportDraft,
            formats: FormatsState,
        ): TeamImportUiState {
            val takingTeams = formats.formats.orEmpty().filter(::takesOwnTeam)
            val format =
                takingTeams.firstOrNull { it.id == draft.formatId }
                    ?: formats.selected?.takeIf(::takesOwnTeam)
                    ?: takingTeams.firstOrNull()
            val option = format?.let(FormatPickerUiState::optionOf)
            val picker = FormatPickerUiState(selected = option, sections = FormatPickerUiState.sectionsOf(takingTeams))
            return TeamImportUiState(option, picker, draft.importing, draft.error)
        }

        private fun takesOwnTeam(format: FormatInfo): Boolean = !format.presetTeam && format.support() == FormatSupport.Playable
    }
}
