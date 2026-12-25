package com.example.thorshowdown.tools

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val DOUBLE_QUOTE = "\""
private const val SINGLE_QUOTE = "'"

/** A block starts at one tab: `\tid: {` (some IDs are quoted). */
private val BLOCK_START = Regex("""^\t"?([a-z0-9]+)"?: \{$""")

/** A field directly in the block sits at exactly two tabs; a `//` comment may follow it. */
private val FIELD = Regex("""^\t\t(\w+): (.+?),(?:\s*//.*)?$""")

/** The lines of each block of a Showdown data table (see [tsBlockFields]), keyed by ID. */
internal fun tsBlocks(source: String): Map<String, List<String>> {
    val blocks = linkedMapOf<String, MutableList<String>>()
    var current: MutableList<String>? = null
    source.lineSequence().forEach { line ->
        val start = BLOCK_START.find(line)
        if (start == null) current?.add(line) else current = blocks.getOrPut(start.groupValues[1]) { mutableListOf() }
    }
    return blocks
}

/**
 * For each block of a Showdown data table (a `data` TypeScript object literal with one block per ID),
 * the raw literal of each [wanted] field, keyed by ID. Only a block's own `key: value,` lines are read, so
 * nested objects, functions and older generations' overrides are skipped.
 */
internal fun tsBlockFields(
    source: String,
    wanted: Set<String>,
): Map<String, Map<String, String>> =
    tsBlocks(source).mapValues { (_, lines) ->
        lines
            .mapNotNull(FIELD::find)
            .map { it.groupValues[1] to it.groupValues[2] }
            .filter { (name, _) -> name in wanted }
            .toMap()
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
