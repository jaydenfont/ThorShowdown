package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.Canaries
import com.example.thorshowdown.qa.Fixture
import com.example.thorshowdown.qa.QaRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Home and back from the menu (both screens go and come back together), then from a battle to the
 * main menu and the active rooms list and back, then log out through the dialog.
 * Spec: e2e/qa/scenarios/MainMenu.md.
 */
@RunWith(AndroidJUnit4::class)
class MainMenuScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun MainMenu_BattleToMenuRoomsAndLogOut_NavigatesAndSignsOut() =
        runBlocking {
            qa.logInToMenu()
            qa.checkpoint(MainMenuCheckpoint.MenuIdle)

            // Compose's test rule only sees resumed screens, so the hidden bottom screen is checked on the screenshot.
            qa.pressHomeOnTopScreen()
            qa.checkpoint(MainMenuCheckpoint.InBackground)
            qa.returnToApp()
            qa.menu.assertShownFor(Canaries.USERNAME)
            qa.menu.assertDisplayed()
            qa.checkpoint(MainMenuCheckpoint.BackFromHome)

            Fixture.BattleStart.pushTo(qa.server)
            qa.battle.assertMovesShown(count = MOVE_COUNT)

            qa.battle.openMenu()
            qa.checkpoint(MainMenuCheckpoint.MenuInBattle)

            qa.menu.openActiveRooms()
            qa.menu.assertRoomRow(ROOM_TITLE)
            qa.checkpoint(MainMenuCheckpoint.ActiveRooms)
            qa.menu.showRoom()
            qa.battle.assertMovesShown(count = MOVE_COUNT)

            qa.battle.openMenu()
            qa.menu.logOut()
            qa.checkpoint(MainMenuCheckpoint.LogoutConfirm)
            qa.menu.confirmLogOut()
            qa.login.assertFormShown()
            qa.checkpoint(MainMenuCheckpoint.LoggedOut)
            assertEquals(1, qa.webSession.signOutCount)
        }

    private companion object {
        const val MOVE_COUNT = 4
        const val ROOM_TITLE = "qa-player vs. qa-opponent"
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/MainMenu.md. */
enum class MainMenuCheckpoint { MenuIdle, InBackground, BackFromHome, MenuInBattle, ActiveRooms, LogoutConfirm, LoggedOut }
