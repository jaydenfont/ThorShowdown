package com.example.thorshowdown.teams

/** What came of reading a team. */
public sealed interface TeamParseResult {
    /** The team's [sets], its [title] if the source has one, and the export [text] they were read from. */
    public data class Parsed(
        val title: String?,
        val sets: List<PokemonSet>,
        val text: String,
    ) : TeamParseResult

    public data class Failed(
        val error: TeamImportError,
    ) : TeamParseResult
}

/** Why a team couldn't be imported. */
public enum class TeamImportError {
    /** Nothing was given. */
    Blank,

    /** A link, but not to a paste the importer can read. */
    UnsupportedLink,

    /** The paste couldn't be downloaded. */
    FetchFailed,

    /** The paste site's reply wasn't a paste. */
    UnreadablePaste,

    /** The text holds no Pokémon. */
    NoPokemon,
}

/** Reads one kind of team text. Parsers only parse: they get the whole text and do no I/O. */
public interface TeamParser {
    public fun parse(text: String): TeamParseResult
}
