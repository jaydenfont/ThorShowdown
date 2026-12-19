package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.FormatInfo

/** Whether the app can play a format yet, and if not, why. */
enum class FormatSupport {
    Playable,

    /** The format needs the player's own team, which comes with team selection (#17). */
    NeedsTeam,

    /** Doubles, triples, multi or free-for-all; the battle menu plays singles only until #28. */
    NotSingles,
}

/**
 * The catalogue doesn't say how many Pokémon are active, so, like Showdown's own client, this
 * guesses from the name and section. Doubles formats are listed outside doubles sections too
 * (e.g. VGC under "Featured Tiers"), so the name is checked as well as the section.
 */
private val NOT_SINGLES_MARKERS = listOf("doubles", "vgc", "triples", "multi", "free-for-all", "2v2")

/** What the app can do with this format today. */
fun FormatInfo.support(): FormatSupport =
    when {
        isNotSingles() -> FormatSupport.NotSingles
        !presetTeam -> FormatSupport.NeedsTeam
        else -> FormatSupport.Playable
    }

private fun FormatInfo.isNotSingles(): Boolean {
    val text = "$name $section".lowercase()
    return NOT_SINGLES_MARKERS.any { it in text }
}
