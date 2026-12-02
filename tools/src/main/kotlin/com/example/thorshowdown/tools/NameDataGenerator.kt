package com.example.thorshowdown.tools

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Builds a Showdown ID → display name table (items or abilities) from the server repo (MIT):
 * `data/items.ts` or `data/abilities.ts`. The result is the app's bundled `items.json` / `abilities.json`.
 */
object NameDataGenerator {
    private const val NAME = "name"

    private val output = Json { prettyPrint = false }
    private val serializer = MapSerializer(String.serializer(), String.serializer())

    fun generate(dataTs: String): String {
        val names =
            tsBlockFields(dataTs, setOf(NAME))
                .filterValues { NAME in it }
                .mapValues { (_, fields) -> tsString(fields.getValue(NAME)) }
        return output.encodeToString(serializer, names)
    }
}
