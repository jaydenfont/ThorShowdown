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
    fun FormatSupport_SinglesFormatWithoutPresetTeam_IsPlayable() {
        val format = format("[Gen 9] OU", FEATURED, presetTeam = false)

        assertEquals(FormatSupport.Playable, format.support())
    }

    @Test
    fun FormatSupport_VgcInFeaturedSection_IsPlayable() {
        val format = format("[Gen 9 Champions] VGC 2026 Reg M-D", FEATURED, presetTeam = false)

        assertEquals(FormatSupport.Playable, format.support())
    }

    @Test
    fun FormatSupport_RandomDoublesBattle_IsPlayable() {
        val format = format("[Gen 9] Random Doubles Battle", SV_DOUBLES, presetTeam = true)

        assertEquals(FormatSupport.Playable, format.support())
    }

    @Test
    fun FormatSupport_TwoVersusTwoDoubles_IsPlayable() {
        val format = format("[Gen 9] 2v2 Doubles", SV_DOUBLES, presetTeam = false)

        assertEquals(FormatSupport.Playable, format.support())
    }

    @Test
    fun FormatSupport_TriplesFormat_IsUnsupported() {
        val format = format("[Gen 7] Triples Custom Game", PAST_GENS, presetTeam = false)

        assertEquals(FormatSupport.Unsupported, format.support())
    }

    @Test
    fun FormatSupport_FormatNameContainingMultiInAWord_IsPlayable() {
        val format = format("[Gen 9] Multibility", OTHER_METAGAMES, presetTeam = false)

        assertEquals(FormatSupport.Playable, format.support())
    }

    @Test
    fun FormatSupport_MultiAndFreeForAllRandomBattles_AreUnsupported() {
        val multi = format("[Gen 9] Multi Random Battle", SV_SINGLES, presetTeam = true)
        val freeForAll = format("[Gen 9] Free-For-All Random Battle", SV_SINGLES, presetTeam = true)

        assertEquals(listOf(FormatSupport.Unsupported, FormatSupport.Unsupported), listOf(multi.support(), freeForAll.support()))
    }

    @Test
    fun FormatSupport_BattleStadiumSingles_IsPlayable() {
        val format = format("[Gen 9 Champions] BSS Reg M-D", FEATURED, presetTeam = false)

        assertEquals(FormatSupport.Playable, format.support())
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
        const val PAST_GENS = "Past Gens Doubles"
        const val OTHER_METAGAMES = "S/V Other Metagames"
    }
}
