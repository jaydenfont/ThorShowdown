package com.example.thorshowdown.teams

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Reads a paste as PokePaste's `/json` endpoint returns it: `{"title", "author", "notes", "paste"}`.
 * The paste is export text, read by [pasteText]; the title becomes the team's title.
 */
public class PokePasteParser(
    private val pasteText: TeamParser,
) : TeamParser {
    override fun parse(text: String): TeamParseResult {
        val paste = decode(text) ?: return TeamParseResult.Failed(TeamImportError.UnreadablePaste)
        return when (val result = pasteText.parse(paste.paste)) {
            is TeamParseResult.Parsed -> result.copy(title = paste.title?.trim()?.ifEmpty { null })
            is TeamParseResult.Failed -> result
        }
    }

    private fun decode(text: String): PasteJson? =
        try {
            json.decodeFromString(PasteJson.serializer(), text)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }

    /** The fields of a paste this parser uses; PokePaste also sends `author` and `notes`. */
    @Serializable
    private data class PasteJson(
        val paste: String,
        val title: String? = null,
    )

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
