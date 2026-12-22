package com.example.thorshowdown.teams

import org.junit.Assert.assertEquals
import org.junit.Test

class PackedTeamTest {
    @Test
    fun PackedTeam_SpeciesOnly_LeavesEveryOtherFieldBlank() {
        val sets = listOf(PokemonSet(species = "Pikachu"))

        val packed = PackedTeam.pack(sets)

        assertEquals("Pikachu|||||||||||", packed)
    }

    @Test
    fun PackedTeam_FullSet_PacksEveryField() {
        val sets =
            listOf(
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
                ),
            )

        val packed = PackedTeam.pack(sets)

        assertEquals(
            "Glimmer|FlutterMane|ChoiceSpecs|Protosynthesis|Moonblast,ShadowBall,DazzlingGleam,PowerGem" +
                "|Timid|4,,,252,,252|F|,0,,,,|S|50|200,Fire,PokeBall,G,,Fairy",
            packed,
        )
    }

    @Test
    fun PackedTeam_NicknameSameAsSpeciesApartFromPunctuation_LeavesSpeciesBlank() {
        val sets = listOf(PokemonSet(name = "MrMime", species = "Mr. Mime", item = "Life Orb"))

        val packed = PackedTeam.pack(sets)

        assertEquals("MrMime||LifeOrb|||||||||", packed)
    }

    @Test
    fun PackedTeam_DefaultLevelAndHappiness_AreLeftBlank() {
        val sets = listOf(PokemonSet(species = "Pikachu", level = 100, happiness = 255))

        val packed = PackedTeam.pack(sets)

        assertEquals("Pikachu|||||||||||", packed)
    }

    @Test
    fun PackedTeam_OnlyTeraType_AddsTheTailWithBlankFields() {
        val sets = listOf(PokemonSet(species = "Pikachu", teraType = "Water"))

        val packed = PackedTeam.pack(sets)

        assertEquals("Pikachu|||||||||||,,,,,Water", packed)
    }

    @Test
    fun PackedTeam_SeveralSets_JoinsThemWithBrackets() {
        val sets = listOf(PokemonSet(species = "Pikachu"), PokemonSet(species = "Raichu", nature = "Timid"))

        val packed = PackedTeam.pack(sets)

        assertEquals("Pikachu|||||||||||]Raichu|||||Timid||||||", packed)
    }
}
