package com.example.thorshowdown.teams

import org.junit.Assert.assertEquals
import org.junit.Test

class TeamInputSelectorTest {
    private val selector = TeamInputSelector()

    @Test
    fun TeamInputSelector_BlankInput_IsInvalid() {
        val input = " \n\t "

        val selection = selector.select(input)

        assertEquals(TeamInputSelection.Invalid(TeamImportError.Blank), selection)
    }

    @Test
    fun TeamInputSelector_PokePasteLink_IsPokePaste() {
        val input = "  https://pokepast.es/5c46f9ec443664cb  "

        val selection = selector.select(input)

        assertEquals(TeamInputSelection.Valid(TeamInputType.PokePaste), selection)
    }

    @Test
    fun TeamInputSelector_PokePasteLinkWithoutSchemeOrWithPath_IsPokePaste() {
        val inputs =
            listOf(
                "pokepast.es/5c46f9ec443664cb",
                "http://www.pokepast.es/5C46F9EC443664CB/raw",
                "https://pokepast.es/5c46f9ec443664cb/",
            )

        val selections = inputs.map(selector::select)

        assertEquals(List(inputs.size) { TeamInputSelection.Valid(TeamInputType.PokePaste) }, selections)
    }

    @Test
    fun TeamInputSelector_OtherLink_IsInvalid() {
        val inputs = listOf("https://example.com/team", "https://pokepast.es/", "http://pokepast.es/create")

        val selections = inputs.map(selector::select)

        assertEquals(List(inputs.size) { TeamInputSelection.Invalid(TeamImportError.UnsupportedLink) }, selections)
    }

    @Test
    fun TeamInputSelector_ExportText_IsExportText() {
        val input = "Pikachu @ Light Ball\n- Thunderbolt"

        val selection = selector.select(input)

        assertEquals(TeamInputSelection.Valid(TeamInputType.ExportText), selection)
    }

    @Test
    fun PokePasteLink_Link_GivesThePasteId() {
        val input = " https://pokepast.es/5C46f9ec443664cb/json "

        val id = PokePasteLink.idOf(input)

        assertEquals("5c46f9ec443664cb", id)
    }
}
