package com.example.thorshowdown.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.showdown.Status
import kotlin.math.abs

private val ITEM_SPACING = 4.dp

private const val OPENING_TURN = 0
private const val STAT_ATTACK = "atk"
private const val STAT_DEFENSE = "def"
private const val STAT_SPECIAL_ATTACK = "spa"
private const val STAT_SPECIAL_DEFENSE = "spd"
private const val STAT_SPEED = "spe"
private const val STAT_ACCURACY = "accuracy"
private const val STAT_EVASION = "evasion"

/** The battle so far, newest at the bottom and scrolled there as lines arrive. */
@Composable
fun ColumnScope.LogPanel(
    log: List<LogTurnUi>,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val itemCount = log.sumOf { 1 + it.lines.size }
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.scrollToItem(itemCount - 1)
    }
    LazyColumn(
        state = listState,
        modifier =
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(TestTags.BATTLE_LOG_PANEL)
                .keyScrollable(listState),
        verticalArrangement = Arrangement.spacedBy(ITEM_SPACING),
    ) {
        log.forEach { turn ->
            item(key = "turn-${turn.number}") {
                Text(
                    turnHeading(turn.number),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = ITEM_SPACING),
                )
            }
            turn.lines.forEachIndexed { index, line ->
                item(key = "turn-${turn.number}-line-$index") { Text(lineText(line), style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
    BackHandler(onBack = onBack)
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().testTag(TestTags.BATTLE_BACK).focusRing()) {
        Text(stringResource(R.string.battle_back))
    }
}

/** Turn 0 is the opening, before the first turn: the lead Pokémon switching in. */
@Composable
private fun turnHeading(number: Int): String =
    if (number == OPENING_TURN) stringResource(R.string.log_opening) else stringResource(R.string.battle_turn, number)

@Composable
private fun lineText(line: LogLine): String =
    when (line) {
        is LogLine.SwitchedIn ->
            stringResource(if (line.dragged) R.string.log_dragged_out else R.string.log_switched_in, actorText(line.actor))
        is LogLine.UsedMove -> stringResource(R.string.log_used_move, actorText(line.actor), line.move)
        is LogLine.Damaged -> hpLine(line.actor, line.hp, line.source, R.string.log_damaged, R.string.log_damaged_from)
        is LogLine.Healed -> hpLine(line.actor, line.hp, line.source, R.string.log_healed, R.string.log_healed_from)
        is LogLine.Fainted -> stringResource(R.string.log_fainted, actorText(line.actor))
        is LogLine.StatusInflicted ->
            stringResource(
                R.string.log_status_inflicted,
                actorText(line.actor),
                conditionText(line.status.code()),
            )
        is LogLine.StatusCured ->
            line.status?.let { stringResource(R.string.log_status_cured, actorText(line.actor), conditionText(it.code())) }
                ?: stringResource(R.string.log_status_cured_unknown, actorText(line.actor))
        is LogLine.StatChanged ->
            stringResource(
                if (line.stages >= 0) R.string.log_stat_rose else R.string.log_stat_fell,
                actorText(line.actor),
                statName(line.stat),
                abs(line.stages),
            )
        is LogLine.WeatherChanged ->
            line.weather?.let { stringResource(R.string.log_weather_started, weatherText(it)) }
                ?: stringResource(R.string.log_weather_ended)
        is LogLine.CouldntMove -> stringResource(R.string.log_couldnt_move, actorText(line.actor), conditionText(line.reason))
        is LogLine.Terastallized -> stringResource(R.string.log_terastallized, actorText(line.actor), line.type)
        is LogLine.MegaEvolved ->
            line.species?.let { stringResource(R.string.log_mega_evolved, actorText(line.actor), it, line.stone) }
                ?: stringResource(R.string.log_mega_evolved_unknown, actorText(line.actor), line.stone)
        is LogLine.UltraBurst ->
            line.species?.let { stringResource(R.string.log_ultra_burst, actorText(line.actor), it, line.item) }
                ?: stringResource(R.string.log_ultra_burst_unknown, actorText(line.actor), line.item)
        is LogLine.SwappedPlaces -> stringResource(R.string.log_swapped_places, actorText(line.actor))
        is LogLine.FormeChanged -> stringResource(R.string.log_forme_changed, actorText(line.actor), line.species)
        is LogLine.IllusionEnded -> stringResource(R.string.log_illusion_ended, actorText(line.actor))
        // The ally is always on the same side, so it's named plainly mid-sentence.
        is LogLine.Commanding -> stringResource(R.string.log_commanding, actorText(line.actor), line.ally.name)
    }

@Composable
private fun actorText(actor: LogActor): String =
    when (actor.owner) {
        Owner.You -> actor.name
        Owner.Opponent -> stringResource(R.string.log_actor_opponent, actor.name)
    }

@Composable
private fun hpLine(
    actor: LogActor,
    hp: HpReading,
    source: String?,
    withoutSource: Int,
    withSource: Int,
): String =
    if (source == null) {
        stringResource(withoutSource, actorText(actor), hpText(hp))
    } else {
        stringResource(withSource, actorText(actor), hpText(hp), conditionText(source))
    }

@Composable
private fun hpText(hp: HpReading): String =
    when (hp) {
        is HpReading.Percent -> stringResource(R.string.log_hp_percent, hp.percent)
        is HpReading.Exact ->
            hp.maxHp?.let { stringResource(R.string.log_hp_exact, hp.hp, it) } ?: stringResource(R.string.log_hp_exact_no_max, hp.hp)
    }

/** The stat's display name; a code we don't know is shown as sent. */
@Composable
private fun statName(code: String): String =
    when (code) {
        STAT_ATTACK -> stringResource(R.string.log_stat_atk)
        STAT_DEFENSE -> stringResource(R.string.log_stat_def)
        STAT_SPECIAL_ATTACK -> stringResource(R.string.log_stat_spa)
        STAT_SPECIAL_DEFENSE -> stringResource(R.string.log_stat_spd)
        STAT_SPEED -> stringResource(R.string.log_stat_spe)
        STAT_ACCURACY -> stringResource(R.string.log_stat_accuracy)
        STAT_EVASION -> stringResource(R.string.log_stat_evasion)
        else -> code
    }

/** A weather's display name; one we don't know is shown as sent. */
@Composable
private fun weatherText(code: String): String = LogWords.weatherNameRes(code)?.let { stringResource(it) } ?: code

/** A status, or a reason for not moving, by its display name; anything else (a move, an item) is shown as sent. */
@Composable
private fun conditionText(code: String): String = LogWords.conditionNameRes(code)?.let { stringResource(it) } ?: code

private fun Status.code(): String =
    when (this) {
        Status.Burn -> "brn"
        Status.Paralysis -> "par"
        Status.Sleep -> "slp"
        Status.Freeze -> "frz"
        Status.Poison -> "psn"
        Status.Toxic -> "tox"
    }
