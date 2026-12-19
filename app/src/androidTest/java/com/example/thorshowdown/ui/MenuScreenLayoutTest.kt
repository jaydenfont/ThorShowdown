package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.showdown.FormatInfo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The menu has to stay usable on the bottom screen, which is smaller than the activity the other
 * instrumented tests run in. Sized after the emulator's second display (the smaller of the two).
 */
@RunWith(AndroidJUnit4::class)
class MenuScreenLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun menuScreen_whileSearching_letsYouScrollToLogOut() {
        compose.setContent {
            Box(Modifier.size(BOTTOM_SCREEN_WIDTH, BOTTOM_SCREEN_HEIGHT)) {
                MenuScreen(
                    username = "qa-player",
                    state = MenuUiState(SearchState.Searching(RANDOM_BATTLE), FormatPickerUiState(), hasUnfinishedBattle = false),
                    onAction = {},
                )
            }
        }

        compose.onNodeWithTag(TestTags.MENU_LOGOUT).performScrollTo().assertIsDisplayed()
    }

    private companion object {
        val BOTTOM_SCREEN_WIDTH = 496.dp
        val BOTTOM_SCREEN_HEIGHT = 408.dp
        val RANDOM_BATTLE = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", "Featured Tiers", presetTeam = true, searchable = true)
    }
}
