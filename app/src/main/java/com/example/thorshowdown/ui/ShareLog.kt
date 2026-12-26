package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.thorshowdown.R

/** Asks to share the diagnostic log (#11); [onClick] should open a [ShareLogDialog]. */
@Composable
fun ShareLogButton(onClick: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    TextButton(
        onClick = {
            // Left open by the login form, it would cover the dialog.
            keyboard?.hide()
            onClick()
        },
        modifier = Modifier.testTag(TestTags.SHARE_LOG).focusRing(),
    ) {
        Text(stringResource(R.string.share_log))
    }
}

/** Says what the log holds before it's shared. */
@Composable
fun BoxScope.ShareLogDialog(
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    InlineDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_log_title)) },
        text = { Text(stringResource(R.string.share_log_text)) },
        confirmButton = {
            TextButton(onClick = onShare, modifier = Modifier.testTag(TestTags.SHARE_LOG_CONFIRM).focusRing()) {
                Text(stringResource(R.string.share_log_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(TestTags.SHARE_LOG_DISMISS).focusRing()) {
                Text(stringResource(R.string.share_log_dismiss))
            }
        },
    )
}
