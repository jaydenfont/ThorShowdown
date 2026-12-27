package com.example.thorshowdown.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.thorshowdown.R
import com.example.thorshowdown.data.types.Effectiveness

private const val NO_EFFECT = "0×"
private const val TIMES = "×"
private const val ONE_OVER = "1/"

/** Fractions with a character of their own, by exponent. */
private val FRACTIONS = mapOf(-1 to "½", -2 to "¼", -3 to "⅛")

/** The exact multiplier, e.g. "2×", "½×" or "1/16×"; [oneHitKo] for a one-hit knockout. */
internal fun shortText(
    effectiveness: Effectiveness,
    oneHitKo: String,
): String =
    when (effectiveness) {
        Effectiveness.NoEffect -> NO_EFFECT
        Effectiveness.OneHitKnockout -> oneHitKo
        is Effectiveness.Multiplier -> multiplier(effectiveness.exponent) + TIMES
    }

private fun multiplier(exponent: Int): String =
    if (exponent >= 0) (1 shl exponent).toString() else FRACTIONS[exponent] ?: (ONE_OVER + (1 shl -exponent))

/** The words that go with a multiplier. */
internal enum class EffectivenessWords(
    @param:StringRes val label: Int,
) {
    ExtremelyEffective(R.string.effectiveness_extremely),
    SuperEffective(R.string.effectiveness_super),
    Neutral(R.string.effectiveness_neutral),
    NotVeryEffective(R.string.effectiveness_not_very),
    MostlyIneffective(R.string.effectiveness_mostly_not),
    NoEffect(R.string.effectiveness_none),
    OneHitKnockout(R.string.effectiveness_one_hit_ko),
    ;

    companion object {
        fun of(effectiveness: Effectiveness): EffectivenessWords =
            when (effectiveness) {
                Effectiveness.NoEffect -> NoEffect
                Effectiveness.OneHitKnockout -> OneHitKnockout
                is Effectiveness.Multiplier ->
                    when {
                        effectiveness.exponent > 1 -> ExtremelyEffective
                        effectiveness.exponent == 1 -> SuperEffective
                        effectiveness.exponent == 0 -> Neutral
                        effectiveness.exponent == -1 -> NotVeryEffective
                        else -> MostlyIneffective
                    }
            }
    }
}

/** The full label on one line, e.g. "2× super effective"; nothing when [effectiveness] is null. */
@Composable
internal fun EffectivenessText(effectiveness: Effectiveness?) {
    if (effectiveness == null) return
    LabelLine(stringResource(EffectivenessWords.of(effectiveness).label, shortText(effectiveness)))
}

/**
 * How a move fares against [foes]: the full label in singles, and the short forms by side in [doubles],
 * e.g. "Left 2× · Right ½×". Nothing without foes to judge.
 */
@Composable
internal fun FoesEffectivenessText(
    foes: List<FoeEffectiveness>,
    doubles: Boolean,
) {
    if (!doubles) {
        EffectivenessText(foes.firstOrNull()?.effectiveness)
        return
    }
    val sides = foes.map { sideText(it) }
    when (sides.size) {
        0 -> Unit
        1 -> LabelLine(sides.single())
        else -> LabelLine(stringResource(R.string.effectiveness_both_foes, sides.first(), sides.last()))
    }
}

@Composable
private fun sideText(foe: FoeEffectiveness): String {
    val side = if (foe.column == LEFT_COLUMN) R.string.effectiveness_foe_left else R.string.effectiveness_foe_right
    return stringResource(side, shortText(foe.effectiveness))
}

@Composable
private fun shortText(effectiveness: Effectiveness): String =
    shortText(effectiveness, stringResource(R.string.effectiveness_one_hit_ko_short))

@Composable
private fun LabelLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
