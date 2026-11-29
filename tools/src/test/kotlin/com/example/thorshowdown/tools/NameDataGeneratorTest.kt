package com.example.thorshowdown.tools

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class NameDataGeneratorTest {
    @Test
    fun NameDataGenerator_ItemsSource_MapsEachIdToItsDisplayName() {
        val names = generate(ITEMS_TS)

        assertEquals(mapOf("leftovers" to "Leftovers", "choicescarf" to "Choice Scarf"), names)
    }

    @Test
    fun NameDataGenerator_QuotedId_IsUnquoted() {
        val names = generate(ABILITIES_TS)

        assertEquals("As One", names.getValue("asoneglastrier"))
    }

    @Test
    fun NameDataGenerator_NestedObjectFields_AreIgnored() {
        val names = generate(ABILITIES_TS)

        assertEquals("Lightning Rod", names.getValue("lightningrod"))
    }

    @Test
    fun NameDataGenerator_NameWithApostropheInDoubleQuotes_IsKept() {
        val names = generate(ITEMS_TS_WITH_APOSTROPHE)

        assertEquals("King's Rock", names.getValue("kingsrock"))
    }

    private fun generate(source: String): Map<String, String> = Json.decodeFromString(NameDataGenerator.generate(source))

    private companion object {
        val ITEMS_TS =
            """
            export const Items: import('../sim/dex-items').ItemDataTable = {
            	leftovers: {
            		name: "Leftovers",
            		spritenum: 242,
            		fling: {
            			basePower: 10,
            		},
            		num: 234,
            	},
            	choicescarf: {
            		name: "Choice Scarf",
            		num: 287,
            	},
            };
            """.trimIndent()

        val ITEMS_TS_WITH_APOSTROPHE =
            """
            export const Items: import('../sim/dex-items').ItemDataTable = {
            	kingsrock: {
            		name: "King's Rock",
            		num: 221,
            	},
            };
            """.trimIndent()

        val ABILITIES_TS =
            """
            export const Abilities: import('../sim/dex-abilities').AbilityDataTable = {
            	lightningrod: {
            		onTryHit(target, source, move) {
            			return null;
            		},
            		flags: {breakable: 1},
            		name: "Lightning Rod",
            		rating: 3,
            		num: 31,
            	},
            	"asoneglastrier": {
            		name: "As One",
            		num: 266,
            	},
            };
            """.trimIndent()
    }
}
