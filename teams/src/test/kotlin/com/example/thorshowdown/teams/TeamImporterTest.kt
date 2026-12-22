package com.example.thorshowdown.teams

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class TeamImporterTest {
    private val fetcher = FakePasteFetcher()
    private val importer = TeamImporter.create(fetcher)

    @Test
    fun TeamImporter_ExportText_ParsesItWithoutFetching() =
        runTest {
            val input = "Pikachu"

            val result = importer.import(input)

            assertEquals(TeamParseResult.Parsed(null, listOf(PokemonSet(species = "Pikachu")), input), result)
            assertEquals(emptyList<String>(), fetcher.requestedIds)
        }

    @Test
    fun TeamImporter_PokePasteLink_FetchesThePasteAndParsesIt() =
        runTest {
            fetcher.reply = """{"title":"Rain Team","paste":"Pelipper"}"""

            val result = importer.import("https://pokepast.es/5c46f9ec443664cb")

            assertEquals(TeamParseResult.Parsed("Rain Team", listOf(PokemonSet(species = "Pelipper")), "Pelipper"), result)
            assertEquals(listOf("5c46f9ec443664cb"), fetcher.requestedIds)
        }

    @Test
    fun TeamImporter_FetchFails_FailsWithFetchFailed() =
        runTest {
            fetcher.failure = IOException("offline")

            val result = importer.import("https://pokepast.es/5c46f9ec443664cb")

            assertEquals(TeamParseResult.Failed(TeamImportError.FetchFailed), result)
        }

    @Test
    fun TeamImporter_InvalidInput_FailsWithoutFetching() =
        runTest {
            val inputs = listOf("", "https://example.com/team")

            val results = inputs.map { importer.import(it) }

            val expected = listOf(TeamParseResult.Failed(TeamImportError.Blank), TeamParseResult.Failed(TeamImportError.UnsupportedLink))
            assertEquals(expected, results)
            assertEquals(emptyList<String>(), fetcher.requestedIds)
        }

    @Test(expected = IllegalArgumentException::class)
    fun TeamImporter_ParserMissingForAType_RefusesToBuild() {
        val parsers = mapOf(TeamInputType.ExportText to ExportTextParser())

        TeamImporter(TeamInputSelector(), fetcher, parsers)
    }

    /** Returns [reply] or throws [failure], recording the paste IDs asked for. */
    private class FakePasteFetcher : PasteFetcher {
        var reply: String = ""
        var failure: IOException? = null
        val requestedIds = mutableListOf<String>()

        override suspend fun fetch(pasteId: String): String {
            requestedIds += pasteId
            failure?.let { throw it }
            return reply
        }
    }
}
