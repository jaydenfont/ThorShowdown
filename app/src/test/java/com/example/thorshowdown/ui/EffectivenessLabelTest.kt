package com.example.thorshowdown.ui

import com.example.thorshowdown.data.types.Effectiveness
import com.example.thorshowdown.data.types.Effectiveness.Multiplier
import com.example.thorshowdown.data.types.Effectiveness.NoEffect
import com.example.thorshowdown.data.types.Effectiveness.OneHitKnockout
import org.junit.Assert.assertEquals
import org.junit.Test

class EffectivenessLabelTest {
    @Test
    fun EffectivenessLabel_ShortText_IsTheExactMultiplier() {
        val texts =
            mapOf(
                Multiplier(4) to "16×",
                Multiplier(3) to "8×",
                Multiplier(2) to "4×",
                Multiplier(1) to "2×",
                Multiplier(0) to "1×",
                Multiplier(-1) to "½×",
                Multiplier(-2) to "¼×",
                Multiplier(-3) to "⅛×",
                Multiplier(-4) to "1/16×",
                NoEffect to "0×",
            )

        texts.forEach { (effectiveness, text) -> assertEquals(text, shortText(effectiveness, ONE_HIT_KO)) }
    }

    @Test
    fun EffectivenessLabel_OneHitKnockout_ShortTextIsTheGivenWord() {
        assertEquals(ONE_HIT_KO, shortText(OneHitKnockout, ONE_HIT_KO))
    }

    @Test
    fun EffectivenessLabel_Words_FollowTheMultiplier() {
        val words: Map<Effectiveness, EffectivenessWords> =
            mapOf(
                Multiplier(4) to EffectivenessWords.ExtremelyEffective,
                Multiplier(3) to EffectivenessWords.ExtremelyEffective,
                Multiplier(2) to EffectivenessWords.ExtremelyEffective,
                Multiplier(1) to EffectivenessWords.SuperEffective,
                Multiplier(0) to EffectivenessWords.Neutral,
                Multiplier(-1) to EffectivenessWords.NotVeryEffective,
                Multiplier(-2) to EffectivenessWords.MostlyIneffective,
                Multiplier(-3) to EffectivenessWords.MostlyIneffective,
                Multiplier(-4) to EffectivenessWords.MostlyIneffective,
                NoEffect to EffectivenessWords.NoEffect,
                OneHitKnockout to EffectivenessWords.OneHitKnockout,
            )

        words.forEach { (effectiveness, word) -> assertEquals(word, EffectivenessWords.of(effectiveness)) }
    }

    private companion object {
        const val ONE_HIT_KO = "OHKO"
    }
}
