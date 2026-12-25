package com.example.thorshowdown.tools

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TypeDataGeneratorTest {
    private val generated: GeneratedTypeData = generate(CURRENT)

    @Test
    fun TypeDataGenerator_SpeciesWithTypes_AreKeyedById() {
        assertEquals(listOf("Dragon", "Ground"), generated.species["garchomp"])
    }

    @Test
    fun TypeDataGenerator_SpeciesWithoutTypes_TakesThoseOfItsBaseSpecies() {
        assertEquals(listOf("Bug"), generated.species["burmysandy"])
    }

    @Test
    fun TypeDataGenerator_CosmeticFormes_GetTheirSpeciesTypes() {
        assertEquals(listOf("Psychic"), generated.species["unownb"])
        assertEquals(listOf("Psychic"), generated.species["unownquestion"])
    }

    @Test
    fun TypeDataGenerator_SpeciesWithNoTypesAnywhere_Fails() {
        val broken = CURRENT.copy(pokedexTs = "\tnowhere: {\n\t\tname: \"Nowhere\",\n\t},")

        assertThrows(IllegalStateException::class.java) { generate(broken) }
    }

    @Test
    fun TypeDataGenerator_Chart_NamesRelationsAndOmitsNeutralPairs() {
        assertEquals(
            mapOf("Fire" to "resists", "Ice" to "weak", "Fairy" to "weak"),
            generated.chart(9).getValue("Dragon"),
        )
        assertEquals("immune", generated.chart(9).getValue("Steel")["Poison"])
    }

    @Test
    fun TypeDataGenerator_KeysThatAreNotTypes_AreDropped() {
        assertEquals(setOf("Poison", "Fairy", "Ghost"), generated.chart(9).getValue("Steel").keys)
    }

    @Test
    fun TypeDataGenerator_TypeWithNothingButNeutral_KeepsAnEmptyEntry() {
        assertEquals(emptyMap<String, String>(), generated.chart(9).getValue("Stellar"))
    }

    @Test
    fun TypeDataGenerator_FutureType_IsLeftOutAsDefenderAndAttacker() {
        val chart = generated.chart(5)

        assertFalse("Fairy" in chart)
        assertEquals(mapOf("Fire" to "resists", "Ice" to "weak"), chart.getValue("Dragon"))
        assertTrue("Fairy" in generated.chart(6))
    }

    @Test
    fun TypeDataGenerator_FutureTypeInALaterGeneration_StaysOutOfEarlierOnes() {
        assertFalse("Stellar" in generated.chart(8))
        assertFalse("Stellar" in generated.chart(1))
    }

    @Test
    fun TypeDataGenerator_OverrideWithDamageTaken_ReplacesTheInheritedOneWhole() {
        assertEquals(mapOf("Ghost" to "resists", "Poison" to "immune"), generated.chart(5).getValue("Steel"))
    }

    @Test
    fun TypeDataGenerator_OverrideWithoutDamageTaken_KeepsTheInheritedOne() {
        assertEquals(mapOf("Dragon" to "immune"), generated.chart(6).getValue("Fairy"))
    }

    @Test
    fun TypeDataGenerator_OverrideThatDoesNotInherit_StartsFromNothing() {
        assertEquals(mapOf("Poison" to "resists"), generated.chart(1).getValue("Steel"))
    }

    @Test
    fun TypeDataGenerator_EveryGeneration_HasItsFullChart() {
        assertEquals((1..9).toSet(), generated.generations.keys)
        assertEquals(setOf("Dragon", "Steel", "Fire", "Ghost", "Ice", "Poison"), generated.chart(4).keys)
    }

    @Test
    fun TypeDataGenerator_GenerationSpecies_HoldOnlyWhatDiffersIncludingLaterOverrides() {
        assertEquals(emptyMap<String, List<String>>(), generated.generations.getValue(6).species)
        assertEquals(mapOf("clefable" to listOf("Normal")), generated.generations.getValue(5).species)
        assertEquals(
            mapOf("clefable" to listOf("Normal"), "garchomp" to listOf("Dragon")),
            generated.generations.getValue(4).species,
        )
    }

    @Test
    fun TypeDataGenerator_GenerationMoves_HoldOnlyWhatDiffersIncludingLaterOverrides() {
        assertEquals(mapOf("charm" to "Normal"), generated.generations.getValue(5).moves)
        assertEquals(mapOf("charm" to "Normal", "bide" to "???"), generated.generations.getValue(1).moves)
    }

    private fun generate(current: ShowdownTypeSources): GeneratedTypeData =
        Json.decodeFromString(TypeDataGenerator.generate(current, OLDER))

    private fun GeneratedTypeData.chart(generation: Int): Map<String, Map<String, String>> = generations.getValue(generation).chart

    private companion object {
        val CURRENT =
            ShowdownTypeSources(
                pokedexTs =
                    """
                    export const Pokedex: import('../sim/dex-species').SpeciesDataTable = {
                    	garchomp: {
                    		name: "Garchomp",
                    		types: ["Dragon", "Ground"],
                    		baseStats: { hp: 108 },
                    	},
                    	clefable: {
                    		name: "Clefable",
                    		types: ["Fairy"],
                    	},
                    	burmy: {
                    		name: "Burmy",
                    		types: ["Bug"],
                    		cosmeticFormes: ["Burmy-Sandy"],
                    	},
                    	burmysandy: {
                    		name: "Burmy-Sandy",
                    		baseSpecies: "Burmy",
                    	},
                    	unown: {
                    		name: "Unown",
                    		types: ["Psychic"],
                    		cosmeticFormes: ["Unown-B", "Unown-Question"],
                    	},
                    };
                    """.trimIndent(),
                typeChartTs =
                    """
                    export const TypeChart: import('../sim/dex-data').TypeDataTable = {
                    	dragon: {
                    		damageTaken: {
                    			Dragon: 0,
                    			Fairy: 1,
                    			Fire: 2,
                    			Ice: 1,
                    		},
                    		HPivs: { atk: 30 },
                    	},
                    	fairy: {
                    		damageTaken: {
                    			Dragon: 3,
                    		},
                    	},
                    	steel: {
                    		damageTaken: {
                    			psn: 3,
                    			sandstorm: 3,
                    			Dragon: 0,
                    			Fairy: 2,
                    			Ghost: 1,
                    			Poison: 3,
                    		},
                    	},
                    	fire: {
                    		damageTaken: {
                    			Dragon: 0,
                    		},
                    	},
                    	ghost: {
                    		damageTaken: {
                    			Dragon: 0,
                    		},
                    	},
                    	ice: {
                    		damageTaken: {
                    			Dragon: 0,
                    		},
                    	},
                    	poison: {
                    		damageTaken: {
                    			Dragon: 0,
                    		},
                    	},
                    	stellar: {
                    		damageTaken: {
                    			Dragon: 0,
                    		},
                    	},
                    };
                    """.trimIndent(),
                movesTs =
                    """
                    export const Moves: import('../sim/dex-moves').MoveDataTable = {
                    	charm: {
                    		type: "Fairy",
                    	},
                    	bide: {
                    		type: "Normal",
                    	},
                    };
                    """.trimIndent(),
            )

        val OLDER =
            mapOf(
                8 to ShowdownTypeSources(typeChartTs = override("stellar", "isNonstandard: 'Future',")),
                6 to ShowdownTypeSources(typeChartTs = override("fairy", "HPivs: { atk: 1 },")),
                5 to
                    ShowdownTypeSources(
                        pokedexTs = override("clefable", "types: [\"Normal\"],"),
                        typeChartTs =
                            override("fairy", "isNonstandard: 'Future',") +
                                override("steel", "damageTaken: {\n\t\t\tGhost: 2,\n\t\t\tPoison: 3,\n\t\t},"),
                        movesTs = override("charm", "type: \"Normal\","),
                    ),
                4 to ShowdownTypeSources(pokedexTs = override("garchomp", "types: [\"Dragon\"],")),
                1 to
                    ShowdownTypeSources(
                        typeChartTs = "\tsteel: {\n\t\tdamageTaken: {\n\t\t\tPoison: 2,\n\t\t},\n\t},\n",
                        movesTs = override("bide", "type: \"???\", // Will look as Normal but it's STAB-less"),
                    ),
            )

        fun override(
            id: String,
            field: String,
        ) = "\t$id: {\n\t\tinherit: true,\n\t\t$field\n\t},\n"
    }
}
