package com.example.thorshowdown.ui

import androidx.annotation.StringRes
import com.example.thorshowdown.R

private val SOURCE_PREFIXES = listOf("item: ", "ability: ", "move: ")

/** A form change (e.g. Disguise breaking: `[from] pokemon: Mimikyu-Busted`): nothing hurt or healed the Pokémon. */
private const val FORM_CHANGE_PREFIX = "pokemon: "

private val WEATHER_NAMES =
    mapOf(
        "RainDance" to R.string.log_weather_rain,
        "SunnyDay" to R.string.log_weather_sun,
        "Sandstorm" to R.string.log_weather_sandstorm,
        "Hail" to R.string.log_weather_hail,
        "Snow" to R.string.log_weather_snow,
        "DesolateLand" to R.string.log_weather_desolate_land,
        "PrimordialSea" to R.string.log_weather_primordial_sea,
        "DeltaStream" to R.string.log_weather_delta_stream,
    )

private val CONDITION_NAMES =
    mapOf(
        "brn" to R.string.log_condition_burn,
        "par" to R.string.log_condition_paralysis,
        "slp" to R.string.log_condition_sleep,
        "frz" to R.string.log_condition_freeze,
        "psn" to R.string.log_condition_poison,
        "tox" to R.string.log_condition_toxic,
        "flinch" to R.string.log_condition_flinch,
        "recharge" to R.string.log_condition_recharge,
    )

/** Turns the codes and prefixes Showdown sends into names a player reads; the words are in string resources. */
internal object LogWords {
    /**
     * A `[from]` source without its `item: `, `ability: ` or `move: ` prefix; null for a form change
     * (`pokemon: Mimikyu-Busted`), which the log words as plain damage.
     */
    fun source(raw: String): String? =
        when {
            raw.startsWith(FORM_CHANGE_PREFIX) -> null
            else -> SOURCE_PREFIXES.firstOrNull { raw.startsWith(it) }?.let { raw.removePrefix(it) } ?: raw
        }

    /** The display name of a weather as Showdown names it (`RainDance`), or null if we don't know it. */
    @StringRes
    fun weatherNameRes(code: String): Int? = WEATHER_NAMES[code]

    /** The display name of a status or a reason a Pokémon couldn't move (`par`, `flinch`), or null if we don't know it. */
    @StringRes
    fun conditionNameRes(code: String): Int? = CONDITION_NAMES[code]
}
