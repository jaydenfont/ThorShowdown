package com.example.thorshowdown.data.names

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/** Display names by Showdown ID (e.g. `choicescarf` → "Choice Scarf"). Empty until the data has loaded. */
interface NameDex {
    val names: StateFlow<Map<String, String>>
}

/** Display names of held items. */
interface ItemDex : NameDex

/** Display names of abilities. */
interface AbilityDex : NameDex

/** Parses a bundled ID → name file (`items.json`, `abilities.json`) written by `:tools:generateMoveData`. */
object NameData {
    fun parse(json: String): Map<String, String> = Json.decodeFromString(json)
}
