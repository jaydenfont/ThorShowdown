/*
 * Partly ported from Pokémon Showdown (`toID` and `Teams.packName`, from `sim/dex-data.ts` and `sim/teams.ts`),
 * MIT License, Copyright (c) 2011-2026 Guangcong Luo and other contributors. See THIRD_PARTY.md.
 */
package com.example.thorshowdown.teams

/** Showdown's two ways of reducing a name: [toId] for lookups, [packName] for packed teams. */
internal object ShowdownIds {
    private val NOT_ID = Regex("[^a-z0-9]+")
    private val NOT_ALPHANUMERIC = Regex("[^A-Za-z0-9]+")

    /** Lowercase letters and digits only, e.g. `Mr. Mime` → `mrmime`. */
    fun toId(name: String): String = name.lowercase().replace(NOT_ID, "")

    /** Letters and digits only, case kept, e.g. `Swords Dance` → `SwordsDance`. */
    fun packName(name: String): String = name.replace(NOT_ALPHANUMERIC, "")
}
