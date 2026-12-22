package com.example.thorshowdown.teams

import org.junit.Assert.assertEquals
import org.junit.Test

class ExportTextParserTest {
    private val parser = ExportTextParser()

    @Test
    fun ExportTextParser_FullSet_ReadsEveryField() {
        val text =
            """
            Glimmer (Flutter Mane) (F) @ Choice Specs
            Ability: Protosynthesis
            Level: 50
            Shiny: Yes
            Happiness: 200
            Pokeball: Poke Ball
            Hidden Power: Fire
            Tera Type: Fairy
            Gigantamax: Yes
            EVs: 4 HP / 252 SpA / 252 Spe
            Timid Nature
            IVs: 0 Atk
            - Moonblast
            - Shadow Ball
            - Dazzling Gleam
            - Power Gem
            """.trimIndent()

        val result = parser.parse(text)

        val expected =
            PokemonSet(
                name = "Glimmer",
                species = "Flutter Mane",
                gender = Gender.Female,
                item = "Choice Specs",
                ability = "Protosynthesis",
                level = 50,
                shiny = true,
                happiness = 200,
                pokeball = "Poke Ball",
                hpType = "Fire",
                teraType = "Fairy",
                gigantamax = true,
                evs = Stats.NO_EVS.copy(hp = 4, spa = 252, spe = 252),
                nature = "Timid",
                ivs = Stats.MAX_IVS.copy(atk = 0),
                moves = listOf("Moonblast", "Shadow Ball", "Dazzling Gleam", "Power Gem"),
            )
        assertEquals(TeamParseResult.Parsed(title = null, sets = listOf(expected), text = text), result)
    }

    @Test
    fun ExportTextParser_SpeciesOnly_UsesDefaults() {
        val text = "Pikachu"

        val result = parser.parse(text)

        assertEquals(listOf(PokemonSet(species = "Pikachu")), result.sets())
    }

    @Test
    fun ExportTextParser_SeparatorsAndHeaders_SplitSetsAndSkipHeaders() {
        val text = "=== [gen9ou] My Team ===\r\n\r\n  Pikachu @ Light Ball  \r\n- Thunderbolt\r\n---\r\nRaichu\r\n\r\n\r\nPichu\r\n"

        val result = parser.parse(text)

        val expected =
            listOf(
                PokemonSet(species = "Pikachu", item = "Light Ball", moves = listOf("Thunderbolt")),
                PokemonSet(species = "Raichu"),
                PokemonSet(species = "Pichu"),
            )
        assertEquals(expected, result.sets())
    }

    @Test
    fun ExportTextParser_NicknameGenderAndNoItem_SplitsTheFirstLine() {
        val text = "Sparky (Pikachu) (M) @ No Item"

        val result = parser.parse(text)

        assertEquals(listOf(PokemonSet(name = "Sparky", species = "Pikachu", gender = Gender.Male)), result.sets())
    }

    @Test
    fun ExportTextParser_TraitAndLowercaseNature_ReadAsAbilityAndNature() {
        val text = "Pikachu\nTrait: Static\nadamant nature"

        val result = parser.parse(text)

        assertEquals(listOf(PokemonSet(species = "Pikachu", ability = "Static", nature = "adamant")), result.sets())
    }

    @Test
    fun ExportTextParser_UnknownLines_AreIgnored() {
        val text = "Pikachu\nDynamax Level: 5\nsomething else\n- Surf"

        val result = parser.parse(text)

        assertEquals(listOf(PokemonSet(species = "Pikachu", moves = listOf("Surf"))), result.sets())
    }

    @Test
    fun ExportTextParser_HiddenPowerMove_DropsTheBrackets() {
        val text = "Pikachu\n- Hidden Power [Ice]\n~ Surf\n-Volt Tackle"

        val result = parser.parse(text)

        assertEquals(listOf("Hidden Power Ice", "Surf", "Volt Tackle"), result.sets().single().moves)
    }

    @Test
    fun ExportTextParser_FrustrationWithoutHappiness_SetsHappinessToZero() {
        val text = "Pikachu\n- Frustration\n\nRaichu\nHappiness: 70\n- Frustration"

        val result = parser.parse(text)

        assertEquals(listOf(0, 70), result.sets().map(PokemonSet::happiness))
    }

    @Test
    fun ExportTextParser_StatNamesAndBadValues_FollowShowdownRules() {
        val text = "Pikachu\nEVs: 252 Attack / 6 SpDef / x Spe / 4 Nonsense\nIVs: 30 Speed / x HP / 20 Spd"

        val result = parser.parse(text)

        val set = result.sets().single()
        assertEquals(Stats.NO_EVS.copy(atk = 252, spd = 6), set.evs)
        assertEquals(Stats.MAX_IVS.copy(spe = 20), set.ivs)
    }

    @Test
    fun ExportTextParser_BadLevelOrHappiness_KeepsTheDefault() {
        val text = "Pikachu\nLevel: high\nHappiness: lots"

        val result = parser.parse(text)

        assertEquals(listOf(PokemonSet(species = "Pikachu")), result.sets())
    }

    @Test
    fun ExportTextParser_NoPokemon_Fails() {
        val text = "=== [gen9ou] Empty ===\n\n---\n"

        val result = parser.parse(text)

        assertEquals(TeamParseResult.Failed(TeamImportError.NoPokemon), result)
    }

    private fun TeamParseResult.sets(): List<PokemonSet> = (this as TeamParseResult.Parsed).sets
}
