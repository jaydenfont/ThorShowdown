package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.FormatInfo

/** Whether the app can play a format, and if not, why. */
enum class FormatSupport {
    /** Singles or doubles (including VGC and 2v2), which the battle menu plays. */
    Playable,

    /** Triples, multi or free-for-all: more than two active Pokémon a side, or more than two players. */
    Unsupported,
}

/**
 * The catalogue doesn't say how many Pokémon are active, so, like Showdown's own client, this guesses
 * from the name and section. Whole words only, so that e.g. "Multibility" (a singles format) isn't
 * taken for a multi battle.
 */
private val UNSUPPORTED_MARKERS = Regex("""\b(triples|multi|free-for-all)\b""")

/** What the app can do with this format today. */
fun FormatInfo.support(): FormatSupport =
    when {
        UNSUPPORTED_MARKERS.containsMatchIn("$name $section".lowercase()) -> FormatSupport.Unsupported
        else -> FormatSupport.Playable
    }
