package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.FakeAppContainer
import com.example.thorshowdown.qa.QaRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pick a format, search for it, then cancel before a match; then import a team, search a format that
 * needs it, see the server refuse a search and send a message, and delete the team. Spec: e2e/qa/scenarios/SearchAndCancel.md.
 */
@RunWith(AndroidJUnit4::class)
class SearchAndCancelScenario {
    @get:Rule val qa = QaRule(FakeAppContainer(pastes = mapOf(PASTE_ID to PASTE_JSON)))

    @Test
    fun SearchAndCancel_PickFormatFindThenCancel_SearchesPickedFormatAndRemembersIt() =
        runBlocking {
            qa.logInToMenu()
            qa.menu.assertFormatPicked(RANDOM_BATTLE_NAME)

            qa.menu.openFormatPicker()
            qa.checkpoint(SearchAndCancelCheckpoint.Picker)
            qa.menu.assertFormatPlayable(RANDOM_BATTLE_ID)
            qa.menu.assertFormatPlayable(OU_ID)
            qa.menu.assertFormatPlayable(VGC_ID)
            qa.menu.assertFormatDisabled(FREE_FOR_ALL_ID)

            qa.menu.pickFormat(BLITZ_ID)
            qa.menu.assertFormatPicked(BLITZ_NAME)
            qa.menu.findBattle()
            qa.server.awaitSent(SEARCH_BLITZ)
            qa.server.push(SEARCHING_BLITZ)
            qa.menu.assertSearching()
            qa.checkpoint(SearchAndCancelCheckpoint.Searching)

            qa.menu.cancelSearch()
            qa.server.awaitSent(CANCEL)
            qa.server.push(NOT_SEARCHING)
            qa.menu.assertIdle()
            qa.menu.assertFormatPicked(BLITZ_NAME)
            qa.checkpoint(SearchAndCancelCheckpoint.Cancelled)

            qa.menu.openFormatPicker()
            qa.menu.assertRecent(BLITZ_ID)
            qa.checkpoint(SearchAndCancelCheckpoint.RecentPick)
            qa.menu.pickFormat(BLITZ_ID)

            importTeamThenSearchWithIt()
        }

    /** Imports a team for OU (after a refused link), searches OU with it, then deletes it. */
    private suspend fun importTeamThenSearchWithIt() {
        qa.menu.openTeams()
        qa.teams.assertEmpty()
        qa.teams.openImport()
        qa.teams.assertImportFormat(OU_NAME)
        qa.teams.importTeam(OTHER_LINK)
        qa.teams.assertImportError()
        qa.checkpoint(SearchAndCancelCheckpoint.ImportError)

        qa.teams.importTeam(PASTE_LINK)
        qa.teams.awaitTeam(TEAM_NAME)
        qa.checkpoint(SearchAndCancelCheckpoint.TeamsList)
        qa.teams.openTeam(TEAM_NAME)
        qa.teams.assertTeamText(TEAM_FIRST_LINE)
        qa.checkpoint(SearchAndCancelCheckpoint.TeamView)
        qa.teams.closeTeam()
        qa.teams.back()

        qa.menu.openFormatPicker()
        qa.menu.pickFormat(OU_ID)
        qa.menu.assertTeamPicked(TEAM_NAME)
        qa.menu.openTeamPicker()
        qa.checkpoint(SearchAndCancelCheckpoint.TeamPicker)
        qa.menu.chooseTeam(TEAM_NAME)
        qa.menu.findBattle()
        assertEquals(GLOBAL_ROOM_PREFIX + USE_TEAM, qa.server.awaitSent(USE_TEAM))
        qa.server.awaitSent(SEARCH_OU)
        qa.server.push(SEARCHING_OU)
        qa.menu.assertSearching()
        qa.checkpoint(SearchAndCancelCheckpoint.SearchingWithTeam)
        qa.menu.cancelSearch()
        qa.server.awaitSent(CANCEL)
        qa.server.push(NOT_SEARCHING)
        qa.menu.assertIdle()

        showServerMessages()

        qa.menu.openTeams()
        qa.teams.openTeam(TEAM_NAME)
        qa.teams.deleteTeam()
        qa.checkpoint(SearchAndCancelCheckpoint.DeleteConfirm)
        qa.teams.confirmDelete()
        qa.teams.assertEmpty()
    }

    /** A popup that refuses a search shows under the format; one while idle shows in the banner until dismissed (#11). */
    private suspend fun showServerMessages() {
        qa.menu.findBattle()
        qa.server.awaitSent(SEARCH_OU)
        qa.server.push(TEAM_REJECTED)
        qa.menu.assertSearchRefused(TEAM_REJECTED_TEXT)
        qa.checkpoint(SearchAndCancelCheckpoint.SearchRefused)

        qa.server.push(RESTARTING)
        qa.menu.assertNotice(RESTARTING_TEXT)
        qa.checkpoint(SearchAndCancelCheckpoint.NoticeShown)
        qa.menu.dismissNotice()
    }

    private companion object {
        const val RANDOM_BATTLE_ID = "gen9randombattle"
        const val RANDOM_BATTLE_NAME = "[Gen 9] Random Battle"
        const val OU_ID = "gen9ou"
        const val OU_NAME = "[Gen 9] OU"
        const val VGC_ID = "gen9championsvgc2026regmd"
        const val FREE_FOR_ALL_ID = "gen9freeforallrandombattle"
        const val BLITZ_ID = "gen9randombattleblitz"
        const val BLITZ_NAME = "[Gen 9] Random Battle (Blitz)"
        const val SEARCH_BLITZ = "/search $BLITZ_ID"
        const val CANCEL = "/cancelsearch"
        const val SEARCHING_BLITZ = "|updatesearch|{\"searching\":[\"$BLITZ_ID\"],\"games\":null}"
        const val NOT_SEARCHING = "|updatesearch|{\"searching\":[],\"games\":null}"
        const val SEARCH_OU = "/search $OU_ID"
        const val SEARCHING_OU = "|updatesearch|{\"searching\":[\"$OU_ID\"],\"games\":null}"

        const val TEAM_REJECTED = "|popup|Your team was rejected for the following reasons:||||- Pelipper needs a different ability."
        const val TEAM_REJECTED_TEXT = "Your team was rejected for the following reasons:\n\n- Pelipper needs a different ability."
        const val RESTARTING = "|popup||html|<strong class=\"message-error\">The server is restarting soon.</strong>"
        const val RESTARTING_TEXT = "The server is restarting soon."

        /** A pokepast.es paste served by the fake container, and the packed team the app must send for it. */
        const val PASTE_ID = "0a1b2c3d4e5f6789"
        const val PASTE_LINK = "https://pokepast.es/$PASTE_ID"
        const val TEAM_NAME = "QA Rain"
        const val TEAM_FIRST_LINE = "Pelipper @ Damp Rock"
        const val PASTE_JSON =
            "{\"title\":\"$TEAM_NAME\",\"author\":\"qa\",\"notes\":\"\"," +
                "\"paste\":\"$TEAM_FIRST_LINE\\r\\nAbility: Drizzle\\r\\n- Hurricane\\r\\n\\r\\nBarraskewda @ Choice Band\\r\\n- Liquidation\"}"
        const val USE_TEAM = "/utm Pelipper||DampRock|Drizzle|Hurricane|||||||]Barraskewda||ChoiceBand||Liquidation|||||||"
        const val OTHER_LINK = "https://example.com/team"

        /** Global commands go to the empty room: `|/utm …`. */
        const val GLOBAL_ROOM_PREFIX = "|"
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/SearchAndCancel.md. */
enum class SearchAndCancelCheckpoint {
    Picker,
    Searching,
    Cancelled,
    RecentPick,
    ImportError,
    TeamsList,
    TeamView,
    TeamPicker,
    SearchingWithTeam,
    SearchRefused,
    NoticeShown,
    DeleteConfirm,
}
