package com.example.thorshowdown.tools.release

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PreviousReleaseTest {
    @Test
    fun PreviousRelease_PreRelease_IsTheReleaseJustBefore() {
        val previous = PreviousRelease.find("v0.1.0-alpha.3", listOf("v0.1.0-alpha.1", "v0.1.0-alpha.2"))

        assertEquals("v0.1.0-alpha.2", previous)
    }

    @Test
    fun PreviousRelease_FirstRelease_IsNull() {
        assertNull(PreviousRelease.find("v0.1.0-alpha.1", emptyList()))
    }

    @Test
    fun PreviousRelease_TwoDigitPreReleaseNumber_ComesAfterOneDigit() {
        val published = listOf("v0.1.0-alpha.10", "v0.1.0-alpha.9", "v0.1.0-alpha.2")

        assertEquals("v0.1.0-alpha.10", PreviousRelease.find("v0.1.0-alpha.11", published))
        assertEquals("v0.1.0-alpha.9", PreviousRelease.find("v0.1.0-alpha.10", published))
    }

    @Test
    fun PreviousRelease_TwoDigitVersionNumbers_ComeAfterOneDigit() {
        val published = listOf("v0.9.0", "v0.10.0", "v0.10.9", "v0.10.10", "v9.0.0", "v10.0.0")

        assertEquals("v0.9.0", PreviousRelease.find("v0.10.0", published))
        assertEquals("v0.10.9", PreviousRelease.find("v0.10.10", published))
        assertEquals("v9.0.0", PreviousRelease.find("v10.0.0", published))
    }

    @Test
    fun PreviousRelease_PreReleaseStages_AreOrderedAlphaBetaRcFull() {
        val published = listOf("v0.1.0", "v0.1.0-rc.1", "v0.1.0-beta.1", "v0.1.0-alpha.7")

        assertEquals("v0.1.0-alpha.7", PreviousRelease.find("v0.1.0-beta.1", published))
        assertEquals("v0.1.0-beta.1", PreviousRelease.find("v0.1.0-rc.1", published))
        assertEquals("v0.1.0", PreviousRelease.find("v0.2.0-alpha.1", published))
    }

    @Test
    fun PreviousRelease_FullRelease_IsTheLastFullRelease() {
        val published = listOf("v0.1.0", "v0.1.1", "v0.2.0-alpha.1", "v0.2.0-rc.1")

        assertEquals("v0.1.1", PreviousRelease.find("v0.2.0", published))
    }

    @Test
    fun PreviousRelease_FirstFullRelease_IsNullDespiteItsPreReleases() {
        assertNull(PreviousRelease.find("v0.1.0", listOf("v0.1.0-alpha.1", "v0.1.0-rc.1")))
    }

    @Test
    fun PreviousRelease_NewerReleases_AreNeverPicked() {
        val published = listOf("v0.2.0", "v0.1.0", "v0.1.1-beta.1", "v0.1.1")

        assertEquals("v0.1.0", PreviousRelease.find("v0.1.1", published))
        assertEquals("v0.1.0", PreviousRelease.find("v0.1.1-alpha.1", published))
    }

    @Test
    fun PreviousRelease_TagsThatAreNotVersions_AreNeverPicked() {
        val published =
            listOf("v0.1.0-alpha.1", "nightly", "", "0.1.0-alpha.2", "v0.1", "v0.1.0-alpha", "v0.1.0-alpha.02", "v0.1.0-dev.1", "xv0.0.9")

        assertEquals("v0.1.0-alpha.1", PreviousRelease.find("v0.1.0-alpha.3", published))
    }

    @Test
    fun PreviousRelease_ReleasedTagIsNotAVersion_Throws() {
        listOf("", "v1", "0.1.0", "v0.1.0-alpha", "v0.1.0\n", "v0.1.0; echo x").forEach { tag ->
            assertThrows(IllegalArgumentException::class.java) { PreviousRelease.find(tag, listOf("v0.0.1")) }
        }
    }
}
