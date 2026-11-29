package com.example.thorshowdown.tools

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One move as bundled in the app's `assets/data/moves.json`. [accuracy] is null for moves that never miss. */
@Serializable
data class GeneratedMove(
    val name: String,
    val type: String,
    val category: String,
    val basePower: Int,
    val accuracy: Int?,
    val priority: Int,
    val description: String,
)

/**
 * Builds the app's move data from the Showdown server repo (MIT): `data/moves.ts` (stats) and
 * `data/text/moves.ts` (descriptions). Both are TypeScript object literals with one block per move;
 * only each block's own `key: value,` lines are read, so nested objects, functions and older
 * generations' overrides are skipped.
 */
object MoveDataGenerator {
    private const val NAME = "name"
    private const val TYPE = "type"
    private const val CATEGORY = "category"
    private const val BASE_POWER = "basePower"
    private const val ACCURACY = "accuracy"
    private const val PRIORITY = "priority"
    private const val DESC = "desc"
    private const val SHORT_DESC = "shortDesc"
    private const val NEVER_MISSES = "true"
    private const val NO_DESCRIPTION = ""

    private val STAT_FIELDS = setOf(NAME, TYPE, CATEGORY, BASE_POWER, ACCURACY, PRIORITY)
    private val TEXT_FIELDS = setOf(DESC, SHORT_DESC)

    private val output = Json { prettyPrint = false }

    fun generate(
        movesTs: String,
        movesTextTs: String,
    ): String {
        val texts = tsBlockFields(movesTextTs, TEXT_FIELDS)
        val moves =
            tsBlockFields(movesTs, STAT_FIELDS).mapValues { (id, fields) ->
                moveFrom(fields, texts[id].orEmpty())
            }
        return output.encodeToString(moves)
    }

    private fun moveFrom(
        stats: Map<String, String>,
        text: Map<String, String>,
    ): GeneratedMove =
        GeneratedMove(
            name = tsString(stats.getValue(NAME)),
            type = tsString(stats.getValue(TYPE)),
            category = tsString(stats.getValue(CATEGORY)),
            basePower = stats.getValue(BASE_POWER).toInt(),
            accuracy = stats.getValue(ACCURACY).takeUnless { it == NEVER_MISSES }?.toInt(),
            priority = stats.getValue(PRIORITY).toInt(),
            description = (text[DESC] ?: text[SHORT_DESC])?.let(::tsString) ?: NO_DESCRIPTION,
        )
}
