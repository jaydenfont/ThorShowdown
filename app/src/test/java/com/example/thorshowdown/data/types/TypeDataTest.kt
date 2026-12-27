package com.example.thorshowdown.data.types

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypeDataTest {
    private val bundled = BundledData.types

    @Test
    fun TypeData_BundledFile_HasEveryGeneration() {
        assertEquals((1..9).toSet(), bundled.generations.keys)
    }

    @Test
    fun TypeData_BundledSpecies_HaveOnlyTypesOfTheCurrentChart() {
        val known =
            bundled.generations
                .getValue(9)
                .chart.keys + NONSTANDARD_TYPES

        val unknown = bundled.species.filterValues { types -> types.isEmpty() || !known.containsAll(types) }

        assertEquals(emptyMap<String, List<String>>(), unknown)
    }

    @Test
    fun TypeData_KnownSpecies_AreFoundByName() {
        assertEquals(listOf("Dragon", "Ground"), bundled.typesOf("Garchomp", generation = 9))
        assertEquals(listOf("Bug"), bundled.typesOf("Burmy-Sandy", generation = 9))
        assertEquals(listOf("Psychic"), bundled.typesOf("Unown-B", generation = 9))
    }

    @Test
    fun TypeData_SpeciesThatChangedTypes_FollowsTheGeneration() {
        assertEquals(listOf("Normal"), bundled.typesOf("Clefable", generation = 5))
        assertEquals(listOf("Fairy"), bundled.typesOf("Clefable", generation = 6))
        assertEquals(listOf("Electric"), bundled.typesOf("Magnemite", generation = 1))
    }

    @Test
    fun TypeData_UnknownSpecies_HasNoTypes() {
        assertNull(bundled.typesOf("Notamon", generation = 9))
    }

    @Test
    fun TypeData_EmptyData_KnowsNothing() {
        assertNull(TypeData.EMPTY.typesOf("Garchomp", generation = 9))
    }

    private companion object {
        /** Showdown's joke and placeholder types, e.g. MissingNo.'s; no battle chart has them. */
        val NONSTANDARD_TYPES = setOf("Bird", "???")
    }
}
