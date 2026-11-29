package com.example.thorshowdown.data.names

import org.junit.Assert.assertEquals
import org.junit.Test

class NameDataTest {
    @Test
    fun NameData_BundledFormat_ParsesEveryIdToItsDisplayName() {
        val names = NameData.parse(BUNDLED)

        assertEquals(mapOf("leftovers" to "Leftovers", "choicescarf" to "Choice Scarf"), names)
    }

    @Test
    fun NameData_Empty_HasNoNames() {
        assertEquals(emptyMap<String, String>(), NameData.parse(EMPTY))
    }

    private companion object {
        const val EMPTY = "{}"
        const val BUNDLED = """{"leftovers":"Leftovers","choicescarf":"Choice Scarf"}"""
    }
}
