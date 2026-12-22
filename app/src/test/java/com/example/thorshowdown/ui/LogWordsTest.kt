package com.example.thorshowdown.ui

import com.example.thorshowdown.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogWordsTest {
    @Test
    fun LogWords_ItemSource_DropsThePrefix() {
        assertEquals("Leftovers", LogWords.source("item: Leftovers"))
    }

    @Test
    fun LogWords_AbilityAndMoveSources_DropThePrefix() {
        assertEquals("Rough Skin", LogWords.source("ability: Rough Skin"))
        assertEquals("Leech Seed", LogWords.source("move: Leech Seed"))
    }

    @Test
    fun LogWords_FormChangeSource_IsNoSource() {
        // Disguise breaking: `|-damage|p1a: Mimikyu|174/224|[from] pokemon: Mimikyu-Busted`
        assertNull(LogWords.source("pokemon: Mimikyu-Busted"))
    }

    @Test
    fun LogWords_PlainSource_IsUnchanged() {
        assertEquals("Stealth Rock", LogWords.source("Stealth Rock"))
    }

    @Test
    fun LogWords_ShowdownWeatherNames_HaveDisplayNames() {
        assertEquals(R.string.log_weather_rain, LogWords.weatherNameRes("RainDance"))
        assertEquals(R.string.log_weather_sun, LogWords.weatherNameRes("SunnyDay"))
        assertEquals(R.string.log_weather_sandstorm, LogWords.weatherNameRes("Sandstorm"))
        assertEquals(R.string.log_weather_snow, LogWords.weatherNameRes("Snow"))
    }

    @Test
    fun LogWords_UnknownWeather_HasNoDisplayName() {
        assertNull(LogWords.weatherNameRes("Fog"))
    }

    @Test
    fun LogWords_StatusCodes_HaveDisplayNames() {
        assertEquals(R.string.log_condition_burn, LogWords.conditionNameRes("brn"))
        assertEquals(R.string.log_condition_paralysis, LogWords.conditionNameRes("par"))
        assertEquals(R.string.log_condition_flinch, LogWords.conditionNameRes("flinch"))
    }

    @Test
    fun LogWords_UnknownCondition_HasNoDisplayName() {
        assertNull(LogWords.conditionNameRes("Stealth Rock"))
    }
}
