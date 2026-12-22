package com.example.thorshowdown.teams

import java.io.IOException
import java.util.EnumMap
import java.util.logging.Logger

/**
 * Imports a team from what the user pasted: [selector] says what kind of input it is, the raw text
 * for that kind is fetched if it lives elsewhere ([fetcher]), and the [parsers] entry for that kind
 * reads it. Parsers never see where their text came from.
 */
public class TeamImporter(
    private val selector: TeamInputSelector,
    private val fetcher: PasteFetcher,
    private val parsers: Map<TeamInputType, TeamParser>,
) {
    init {
        require(parsers.keys.containsAll(TeamInputType.entries)) { "$MISSING_PARSER_MESSAGE ${TeamInputType.entries - parsers.keys}" }
    }

    public suspend fun import(input: String): TeamParseResult =
        when (val selection = selector.select(input)) {
            is TeamInputSelection.Invalid -> TeamParseResult.Failed(selection.error)
            is TeamInputSelection.Valid -> parseAs(selection.type, input)
        }

    private suspend fun parseAs(
        type: TeamInputType,
        input: String,
    ): TeamParseResult {
        val raw =
            try {
                rawTextOf(type, input)
            } catch (e: IOException) {
                logger.warning { "Couldn't fetch the paste: ${e.message}" }
                return TeamParseResult.Failed(TeamImportError.FetchFailed)
            }
        return parsers.getValue(type).parse(raw)
    }

    /** The text the parser for [type] reads: the input itself, or the paste it links to. */
    private suspend fun rawTextOf(
        type: TeamInputType,
        input: String,
    ): String =
        when (type) {
            TeamInputType.ExportText -> input
            TeamInputType.PokePaste -> fetcher.fetch(checkNotNull(PokePasteLink.idOf(input)) { NOT_A_PASTE_LINK_MESSAGE })
        }

    public companion object {
        private val logger: Logger = Logger.getLogger(TeamImporter::class.java.name)
        private const val MISSING_PARSER_MESSAGE = "No parser for"
        private const val NOT_A_PASTE_LINK_MESSAGE = "Selected as a PokePaste link but has no paste ID"

        /** The importer with the standard parsers: export text, and PokePaste read through the same export text rules. */
        public fun create(fetcher: PasteFetcher): TeamImporter {
            val exportText = ExportTextParser()
            val parsers =
                EnumMap<TeamInputType, TeamParser>(TeamInputType::class.java).apply {
                    put(TeamInputType.ExportText, exportText)
                    put(TeamInputType.PokePaste, PokePasteParser(exportText))
                }
            return TeamImporter(TeamInputSelector(), fetcher, parsers)
        }
    }
}
