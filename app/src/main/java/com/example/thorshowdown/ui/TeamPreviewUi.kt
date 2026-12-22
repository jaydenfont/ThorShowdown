package com.example.thorshowdown.ui

/** How many Pokémon are picked when neither the request nor `|teampreview|` gives a count: the lead in singles. */
internal const val LEAD_ONLY_PICK_COUNT = 1

/**
 * Team preview for the bottom screen. Our own team is [BattleUiState.party]; this holds what
 * only preview has: how many to pick and the opponent's team.
 */
data class TeamPreviewUi(
    /** How many Pokémon to pick, in order; the first one leads. */
    val pickCount: Int,
    /** The opponent's species as previewed. Some formes are hidden, e.g. `Urshifu-*`. */
    val opponent: List<String>,
)

/**
 * The pick order after tapping [slot]: a picked slot is removed (later picks move up), an unpicked
 * one is added last while fewer than [count] are picked. With a lead-only pick the new slot
 * replaces the lead, so changing your mind is one tap.
 */
fun togglePick(
    picks: List<Int>,
    slot: Int,
    count: Int,
): List<Int> =
    when {
        slot in picks -> picks - slot
        picks.size < count -> picks + slot
        count == LEAD_ONLY_PICK_COUNT -> listOf(slot)
        else -> picks
    }
