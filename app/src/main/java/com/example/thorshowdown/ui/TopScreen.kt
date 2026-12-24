package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.ui.web.BattleWebView

private val STATUS_PADDING = 32.dp
private val BAR_PADDING = 12.dp

/**
 * Display 0: the current battle in Showdown's web client (view only), or a status line.
 * The WebView is created once logged in and kept while idle, hidden behind the status.
 */
@Composable
fun TopScreen(state: TopUiState) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (state.loggedInUsername != null) {
            BattleWebView(state.battleRoomId, state.battleLoad, Modifier.fillMaxSize())
        }
        if (state.battleRoomId == null) {
            StatusText(state.loggedInUsername)
        }
        if (state.reconnecting) {
            ReconnectingBar(Modifier.align(Alignment.TopCenter))
        }
    }
}

/** A strip over the top of the battle: what's shown is frozen until the connection is back. */
@Composable
private fun ReconnectingBar(modifier: Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier.fillMaxWidth().testTag(TestTags.TOP_RECONNECTING),
    ) {
        Text(
            stringResource(R.string.top_reconnecting),
            modifier = Modifier.padding(BAR_PADDING),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatusText(loggedInUsername: String?) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center) {
            val text =
                loggedInUsername
                    ?.let { stringResource(R.string.top_no_battle, it) }
                    ?: stringResource(R.string.top_log_in_below)
            Text(
                text,
                modifier = Modifier.padding(STATUS_PADDING),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}
