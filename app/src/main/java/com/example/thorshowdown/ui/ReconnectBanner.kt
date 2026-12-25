package com.example.thorshowdown.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R

private val BANNER_PADDING = 12.dp
private val BANNER_SPACING = 12.dp
private val SPINNER_SIZE = 20.dp
private const val SCRIM_ALPHA = 0.4f

/** Says the connection dropped and which attempt is under way; Log out is the one action left open. */
@Composable
fun ReconnectBanner(
    state: ReconnectingUi,
    onAction: (UserAction) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth().testTag(TestTags.RECONNECT_BANNER),
    ) {
        Row(
            modifier = Modifier.padding(BANNER_PADDING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BANNER_SPACING),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(SPINNER_SIZE))
            Text(
                stringResource(R.string.reconnect_banner, state.attempt),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(
                onClick = { onAction(UserAction.LogOut) },
                modifier = Modifier.testTag(TestTags.RECONNECT_LOG_OUT).focusRing(),
            ) {
                Text(stringResource(R.string.reconnect_log_out))
            }
        }
    }
}

/**
 * Dims what's underneath and swallows every touch, so nothing can be sent while there's no connection.
 * Goes on top of the screen's content, inside a [Box].
 */
@Composable
fun BoxScope.DisconnectedScrim() {
    Box(
        modifier =
            Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                .testTag(TestTags.RECONNECT_SCRIM)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                },
    )
}
