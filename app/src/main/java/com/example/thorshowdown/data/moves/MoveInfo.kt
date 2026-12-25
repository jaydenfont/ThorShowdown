package com.example.thorshowdown.data.moves

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val STATUS_CATEGORY = "Status"

/**
 * What the app knows about a move, from the bundled Showdown data. [accuracy] is null for moves that never miss.
 * [typeVaries] marks moves that can change their own type and [fixedDamage] those whose damage types don't scale.
 */
@Serializable
data class MoveInfo(
    val name: String,
    val type: String,
    val category: String,
    val basePower: Int,
    val accuracy: Int?,
    val priority: Int,
    val description: String,
    val typeVaries: Boolean = false,
    val fixedDamage: Boolean = false,
    val oneHitKo: Boolean = false,
    val sound: Boolean = false,
) {
    /** Whether the move deals no damage itself. */
    val isStatus: Boolean get() = category == STATUS_CATEGORY
}

/** Looks up moves by Showdown move ID (e.g. `thunderbolt`). Empty until the data has loaded. */
interface MoveDex {
    val moves: StateFlow<Map<String, MoveInfo>>
}

/** Parses the bundled `assets/data/moves.json` written by `:tools:generateMoveData`. */
object MoveData {
    fun parse(json: String): Map<String, MoveInfo> = Json.decodeFromString(json)
}
