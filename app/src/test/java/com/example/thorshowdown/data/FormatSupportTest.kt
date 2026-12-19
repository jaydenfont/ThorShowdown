package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.toId
import org.junit.Assert.assertEquals
import org.junit.Test

/** Cases are formats from the live server's catalogue, in the sections it lists them under. */
class FormatSupportTest {
    @Test
    fun FormatSupport_RandomSinglesBattle_IsPlayable() {
        val format = format("[Gen 9] Random Battle", FEATURED, presetTeam = true)

        assertEquals(FormatSupport.Playable, format.support())
    }

    @Test
    fun FormatSupport_SinglesFormatWithoutPresetTeam_NeedsTeam() {
        val format = format("[Gen 9] OU", FEATURED, presetTeam = false)

        assertEquals(FormatSupport.NeedsTeam, format.support())
    }

    @Test
    fun FormatSupport_VgcInFeaturedSection_IsNotSingles() {
        val format = format("[Gen 9 Champions] VGC 2026 Reg M-D", FEATURED, presetTeam = false)

        assertEquals(FormatSupport.NotSingles, format.support())
    }

    @Test
    fun FormatSupport_RandomDoublesBattle_IsNotSingles() {
        val format = format("[Gen 9] Random Doubles Battle", SV_DOUBLES, presetTeam = true)

        assertEquals(FormatSupport.NotSingles, format.support())
    }

    @Test
    fun FormatSupport_DoublesSectionFormatWithoutDoublesInName_IsNotSingles() {
        val format = format("[Gen 9] Custom Game Two", SV_DOUBLES, presetTeam = true)

        assertEquals(FormatSupport.NotSingles, format.support())
    }

    @Test
    fun FormatSupport_MultiAndFreeForAllRandomBattles_AreNotSingles() {
        val multi = format("[Gen 9] Multi Random Battle", SV_SINGLES, presetTeam = true)
        val freeForAll = format("[Gen 9] Free-For-All Random Battle", SV_SINGLES, presetTeam = true)

        assertEquals(listOf(FormatSupport.NotSingles, FormatSupport.NotSingles), listOf(multi.support(), freeForAll.support()))
    }

    @Test
    fun FormatSupport_BattleStadiumSingles_IsSinglesNeedingTeam() {
        val format = format("[Gen 9 Champions] BSS Reg M-D", FEATURED, presetTeam = false)

        assertEquals(FormatSupport.NeedsTeam, format.support())
    }

    private fun format(
        name: String,
        section: String,
        presetTeam: Boolean,
    ) = FormatInfo(toId(name), name, section, presetTeam, searchable = true)

    private companion object {
        const val FEATURED = "Featured Tiers"
        const val SV_SINGLES = "S/V Singles"
        const val SV_DOUBLES = "S/V Doubles"
    }
}
