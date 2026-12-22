package com.example.thorshowdown.teams

/** The kinds of team input there are, each read by its own [TeamParser]. */
public enum class TeamInputType {
    /** Showdown export text, pasted in. */
    ExportText,

    /** A pokepast.es link; the paste is fetched, then read. */
    PokePaste,
}

/** Whether an input can be imported, and as what. */
public sealed interface TeamInputSelection {
    public data class Valid(
        val type: TeamInputType,
    ) : TeamInputSelection

    public data class Invalid(
        val error: TeamImportError,
    ) : TeamInputSelection
}

/**
 * Checks an input once and says which [TeamInputType] it is, so it goes straight to the right parser.
 * Blank input is invalid; a pokepast.es link is [TeamInputType.PokePaste]; any other link is
 * unsupported; anything else is taken as export text.
 */
public class TeamInputSelector {
    public fun select(input: String): TeamInputSelection {
        val trimmed = input.trim()
        return when {
            trimmed.isEmpty() -> TeamInputSelection.Invalid(TeamImportError.Blank)
            PokePasteLink.idOf(trimmed) != null -> TeamInputSelection.Valid(TeamInputType.PokePaste)
            LINK.matches(trimmed) -> TeamInputSelection.Invalid(TeamImportError.UnsupportedLink)
            else -> TeamInputSelection.Valid(TeamInputType.ExportText)
        }
    }

    private companion object {
        /** One word that starts with a scheme or is a dotted host followed by a path. */
        val LINK = Regex("""^(https?://\S+|[\w-]+(\.[\w-]+)+/\S*)$""", RegexOption.IGNORE_CASE)
    }
}

/** Links to pokepast.es pastes, e.g. `https://pokepast.es/5c46f9ec443664cb`, with or without scheme or a trailing path. */
public object PokePasteLink {
    private val PASTE_LINK = Regex("""^(?:https?://)?(?:www\.)?pokepast\.es/([0-9a-f]+)(?:/\S*)?$""", RegexOption.IGNORE_CASE)

    /** The paste ID (lowercase hex) of the link [input], or null if it isn't one. */
    public fun idOf(input: String): String? =
        PASTE_LINK
            .matchEntire(input.trim())
            ?.groupValues
            ?.get(1)
            ?.lowercase()
}
