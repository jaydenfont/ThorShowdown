package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.ComposeTestRule

/** A cold start on the emulator can take ~10 s before the first frame (Keystore, WebView). */
private const val SCREEN_TIMEOUT_MILLIS = 20_000L

/** Waits until a node tagged [tag] exists on either screen. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.awaitTag(tag: String) {
    waitUntilAtLeastOneExists(hasTestTag(tag), SCREEN_TIMEOUT_MILLIS)
}

/** Waits until the node tagged [tag] shows [text] (as part of its text). */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.awaitText(
    tag: String,
    text: String,
) {
    waitUntilAtLeastOneExists(hasTestTag(tag) and hasText(text, substring = true), SCREEN_TIMEOUT_MILLIS)
}

/** Waits until some node inside the one tagged [tag] (e.g. a line of a list) shows [text]. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.awaitTextWithin(
    tag: String,
    text: String,
) {
    waitUntilAtLeastOneExists(hasAnyAncestor(hasTestTag(tag)) and hasText(text, substring = true), SCREEN_TIMEOUT_MILLIS)
}

/** Waits until no node tagged [tag] is left on either screen. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.awaitGone(tag: String) {
    waitUntilDoesNotExist(hasTestTag(tag), SCREEN_TIMEOUT_MILLIS)
}

/** Waits until the node tagged [tag] is selected, e.g. a picked card. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.awaitSelected(tag: String) {
    waitUntilAtLeastOneExists(hasTestTag(tag) and isSelected(), SCREEN_TIMEOUT_MILLIS)
}
