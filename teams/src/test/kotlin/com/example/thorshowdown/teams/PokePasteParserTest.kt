package com.example.thorshowdown.teams

import org.junit.Assert.assertEquals
import org.junit.Test

class PokePasteParserTest {
    private val parser = PokePasteParser(ExportTextParser())

    @Test
    fun PokePasteParser_PasteWithTitle_ParsesThePasteUnderItsTitle() {
        val json = """{"title":"Rain Team","author":"someone","notes":"","paste":"Pelipper @ Damp Rock\r\n- Hurricane"}"""

        val result = parser.parse(json)

        val expected =
            TeamParseResult.Parsed(
                title = "Rain Team",
                sets = listOf(PokemonSet(species = "Pelipper", item = "Damp Rock", moves = listOf("Hurricane"))),
                text = "Pelipper @ Damp Rock\r\n- Hurricane",
            )
        assertEquals(expected, result)
    }

    @Test
    fun PokePasteParser_BlankTitle_HasNoTitle() {
        val json = """{"title":"  ","paste":"Pikachu"}"""

        val result = parser.parse(json)

        assertEquals(null, (result as TeamParseResult.Parsed).title)
    }

    @Test
    fun PokePasteParser_NotJson_Fails() {
        val json = "<html>Not found</html>"

        val result = parser.parse(json)

        assertEquals(TeamParseResult.Failed(TeamImportError.UnreadablePaste), result)
    }

    @Test
    fun PokePasteParser_NoPasteField_Fails() {
        val json = """{"title":"Rain Team"}"""

        val result = parser.parse(json)

        assertEquals(TeamParseResult.Failed(TeamImportError.UnreadablePaste), result)
    }

    @Test
    fun PokePasteParser_EmptyPaste_FailsWithNoPokemon() {
        val json = """{"title":"Rain Team","paste":""}"""

        val result = parser.parse(json)

        assertEquals(TeamParseResult.Failed(TeamImportError.NoPokemon), result)
    }
}
