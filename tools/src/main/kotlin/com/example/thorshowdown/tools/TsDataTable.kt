package com.example.thorshowdown.tools

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val DOUBLE_QUOTE = "\""
private const val SINGLE_QUOTE = "'"

/** A block starts at one tab: `\tid: {` (some IDs are quoted). */
private val BLOCK_START = Regex("""^\t"?([a-z0-9]+)"?: \{$""")

/** A field directly in the block sits at exactly two tabs. */
private val FIELD = Regex("""^\t\t(\w+): (.+),$""")

/**
 * For each block of a Showdown data table (a `data` TypeScript object literal with one block per ID),
 * the raw literal of each [wanted] field, keyed by ID. Only a block's own `key: value,` lines are read, so
 * nested objects, functions and older generations' overrides are skipped.
 */
internal fun tsBlockFields(
    source: String,
    wanted: Set<String>,
): Map<String, Map<String, String>> {
    val blocks = linkedMapOf<String, MutableMap<String, String>>()
    var current: MutableMap<String, String>? = null
    source.lineSequence().forEach { line ->
        BLOCK_START.find(line)?.let { current = blocks.getOrPut(it.groupValues[1]) { mutableMapOf() } }
        val field = FIELD.find(line) ?: return@forEach
        if (field.groupValues[1] in wanted) current?.put(field.groupValues[1], field.groupValues[2])
    }
    return blocks
}

/** A JS string literal: double-quoted ones decode as JSON strings; single-quoted ones have no escapes here. */
internal fun tsString(literal: String): String =
    if (literal.startsWith(SINGLE_QUOTE)) {
        literal.removeSurrounding(SINGLE_QUOTE)
    } else {
        try {
            Json.decodeFromString<String>(literal)
        } catch (e: SerializationException) {
            literal.removeSurrounding(DOUBLE_QUOTE)
        }
    }
