package com.example.thorshowdown.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.data.NoticeContent
import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.data.local.StoreKind

private val BANNER_PADDING = 12.dp
private val BANNER_SPACING = 12.dp
private val MAX_TEXT_HEIGHT = 96.dp

/**
 * A message to read, over any screen, until it's dismissed (#11). It never takes focus by itself, and
 * Back doesn't dismiss it; the D-pad scrolls its text. The text is shown as is: no markup, no links.
 */
@Composable
fun NoticeBanner(
    state: NoticeUi,
    onAction: (UserAction) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag(TestTags.NOTICE_BANNER),
    ) {
        Column(modifier = Modifier.padding(BANNER_PADDING)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BANNER_SPACING),
            ) {
                Text(headingOf(state.content), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (state.more > 0) {
                    Text(stringResource(R.string.notice_more, state.more), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(
                    onClick = { onAction(UserAction.DismissNotice(state.id)) },
                    modifier = Modifier.testTag(TestTags.NOTICE_DISMISS).focusRing(),
                ) {
                    Text(stringResource(R.string.notice_dismiss))
                }
            }
            // Keyed, so the next notice starts at its top.
            key(state.id) {
                val scroll = rememberScrollState()
                Text(
                    textOf(state.content),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = MAX_TEXT_HEIGHT)
                            .testTag(TestTags.NOTICE_TEXT)
                            .keyScrollable(scroll)
                            .verticalScroll(scroll),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun headingOf(content: NoticeContent): String =
    when (content) {
        is NoticeContent.FromServer -> stringResource(R.string.notice_from_server)
        is NoticeContent.Storage, NoticeContent.LogNotExported -> stringResource(R.string.notice_storage)
    }

@Composable
private fun textOf(content: NoticeContent): String =
    when (content) {
        is NoticeContent.FromServer -> content.text
        is NoticeContent.Storage -> stringResource(storageTextOf(content.store, content.operation))
        NoticeContent.LogNotExported -> stringResource(R.string.notice_log_not_exported)
    }

/** Formats and teams are only read, saved or reset (removing one is a save), and unread formats aren't a notice. */
@StringRes
internal fun storageTextOf(
    store: StoreKind,
    operation: StorageOperation,
): Int =
    when (store) {
        StoreKind.Login ->
            when (operation) {
                StorageOperation.Read -> R.string.notice_login_read
                StorageOperation.Save -> R.string.notice_login_save
                StorageOperation.Delete -> R.string.notice_login_delete
                StorageOperation.Reset -> R.string.notice_login_reset
            }
        StoreKind.Formats ->
            when (operation) {
                StorageOperation.Reset -> R.string.notice_formats_reset
                StorageOperation.Read, StorageOperation.Save, StorageOperation.Delete -> R.string.notice_formats_save
            }
        StoreKind.Teams ->
            when (operation) {
                StorageOperation.Read -> R.string.notice_teams_read
                StorageOperation.Save, StorageOperation.Delete -> R.string.notice_teams_save
                StorageOperation.Reset -> R.string.notice_teams_reset
            }
    }
