package com.example.thorshowdown.showdown

/** A decision for one request. */
public sealed interface Choice {
    /**
     * One action per active slot, left to right: one in singles, two in doubles. Sent together,
     * e.g. `move 2 +1, move 1 terastallize`.
     */
    public data class Actions(
        val slots: List<SlotChoice>,
    ) : Choice

    /**
     * At team preview: bring the Pokémon at [slots] (1-based, team order), the first one leading.
     * The server fills in any slots left out.
     */
    public data class Team(
        val slots: List<Int>,
    ) : Choice

    /** Let the server choose. */
    public data object Default : Choice

    /** Cancel the choice already sent for this request. */
    public data object Undo : Choice
}

/** What one active slot does this turn. Slots are 1-based, as in the request. */
public sealed interface SlotChoice {
    /**
     * Use the move in [slot] (1-4) at [target] (doubles only, for moves that take one), optionally
     * using a [gimmick] first (Mega Evolution, Terastallization…).
     */
    public data class Move(
        val slot: Int,
        val target: TargetLoc? = null,
        val gimmick: Gimmick? = null,
    ) : SlotChoice

    /** Switch to the Pokémon at [slot] in the request's team order. */
    public data class Switch(
        val slot: Int,
    ) : SlotChoice

    /** Do nothing with this slot: it has fainted with no replacement, or it needn't switch. */
    public data object Pass : SlotChoice
}

/** Protocol text for this choice, e.g. `move 1 terastallize`. */
internal fun Choice.toProtocol(): String =
    when (this) {
        is Choice.Actions -> slots.joinToString(Protocol.Choice.SLOT_SEPARATOR) { it.toProtocol() }
        is Choice.Team -> "${Protocol.Choice.TEAM}${Protocol.ARG_SEPARATOR}${slots.joinToString(Protocol.Choice.TEAM_SLOT_SEPARATOR)}"
        Choice.Default -> Protocol.Choice.DEFAULT
        Choice.Undo -> Protocol.Choice.UNDO
    }

private fun SlotChoice.toProtocol(): String =
    when (this) {
        is SlotChoice.Move -> moveText(this)
        is SlotChoice.Switch -> "${Protocol.Choice.SWITCH}${Protocol.ARG_SEPARATOR}$slot"
        SlotChoice.Pass -> Protocol.Choice.PASS
    }

/** Showdown's own order: the move, then the target, then the gimmick. */
private fun moveText(move: SlotChoice.Move): String {
    val parts = mutableListOf(Protocol.Choice.MOVE, move.slot.toString())
    move.target?.let { parts += it.toProtocol() }
    move.gimmick?.let { parts += it.keyword }
    return parts.joinToString(Protocol.ARG_SEPARATOR)
}
