package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R

private val PREVIEW_SPACING = 8.dp
private val PREVIEW_CARD_PADDING = 8.dp
private const val PREVIEW_COLUMNS = 2
private const val SPECIES_SEPARATOR = " · "

/**
 * Team preview (#27): our six as cards to tap in order (badges 1..N, the first leads), the
 * opponent's six as a line of species, and Confirm once N are picked. After Confirm the picks stay
 * shown, read-only, under the usual waiting status with Cancel choice.
 */
@Composable
fun ColumnScope.TeamPreviewPanel(
    state: BattleUiState,
    preview: TeamPreviewUi,
    onAction: (UserAction) -> Unit,
) {
    // The pick order is screen state: the server only hears the final order, on Confirm.
    var picks by rememberSaveable(state.roomId) { mutableStateOf(emptyList<Int>()) }
    val choosing = state.phase == BattlePhase.TeamPreview

    if (choosing) {
        val instruction =
            if (preview.pickCount == LEAD_ONLY_PICK_COUNT) {
                stringResource(R.string.preview_pick_lead)
            } else {
                pluralStringResource(R.plurals.preview_pick_team, preview.pickCount, preview.pickCount)
            }
        Text(instruction, style = MaterialTheme.typography.titleSmall)
    } else {
        WaitingStatus(state, onAction)
    }
    if (preview.opponent.isNotEmpty()) {
        Text(
            stringResource(R.string.preview_opponent, preview.opponent.joinToString(SPECIES_SEPARATOR)),
            modifier = Modifier.testTag(TestTags.PREVIEW_OPPONENT),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(PREVIEW_COLUMNS),
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(PREVIEW_SPACING),
        verticalArrangement = Arrangement.spacedBy(PREVIEW_SPACING),
    ) {
        items(state.party, key = PartyMember::slot) { member ->
            PreviewCard(
                member = member,
                pickNumber = picks.indexOf(member.slot).takeIf { it >= 0 }?.plus(1),
                enabled = choosing,
                onToggle = { picks = togglePick(picks, member.slot, preview.pickCount) },
            )
        }
    }
    if (choosing) {
        Button(
            onClick = { onAction(UserAction.ChooseTeamOrder(picks)) },
            enabled = picks.size == preview.pickCount,
            modifier = Modifier.fillMaxWidth().testTag(TestTags.PREVIEW_CONFIRM).focusRing(),
        ) {
            Text(stringResource(R.string.preview_confirm))
        }
    }
}

/** One of our Pokémon at preview: name, item, ability and Tera type, with its pick number when picked. */
@Composable
private fun PreviewCard(
    member: PartyMember,
    pickNumber: Int?,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val colors =
        if (pickNumber != null) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        }
    Card(
        colors = colors,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TestTags.previewMember(member.slot))
                .focusRing(CardDefaults.shape)
                .selectable(selected = pickNumber != null, enabled = enabled, onClick = onToggle),
    ) {
        Column(modifier = Modifier.padding(PREVIEW_CARD_PADDING), verticalArrangement = Arrangement.spacedBy(PREVIEW_SPACING / 2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(PREVIEW_SPACING), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.party_level, member.species, member.level),
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold,
                )
                pickNumber?.let {
                    Text(
                        it.toString(),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            val small = MaterialTheme.typography.bodySmall
            if (member.item.isNotEmpty()) Text(stringResource(R.string.party_item, member.item), style = small)
            if (member.ability.isNotEmpty()) Text(stringResource(R.string.party_ability, member.ability), style = small)
            member.teraType?.let { Text(stringResource(R.string.party_tera, it), style = small) }
        }
    }
}
