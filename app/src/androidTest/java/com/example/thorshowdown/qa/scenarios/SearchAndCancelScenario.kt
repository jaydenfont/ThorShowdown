package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.QaRule
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pick a format, search for it, then cancel before a match. Spec: qa/scenarios/SearchAndCancel.md. */
@RunWith(AndroidJUnit4::class)
class SearchAndCancelScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun SearchAndCancel_PickFormatFindThenCancel_SearchesPickedFormatAndRemembersIt() =
        runBlocking {
            qa.logInToLobby()
            qa.lobby.assertFormatPicked(RANDOM_BATTLE_NAME)

            qa.lobby.openFormatPicker()
            qa.checkpoint(SearchAndCancelCheckpoint.Picker)
            qa.lobby.assertFormatPlayable(RANDOM_BATTLE_ID)
            qa.lobby.assertFormatDisabled(OU_ID)
            qa.lobby.assertFormatDisabled(VGC_ID)

            qa.lobby.pickFormat(BLITZ_ID)
            qa.lobby.assertFormatPicked(BLITZ_NAME)
            qa.lobby.findBattle()
            qa.server.awaitSent(SEARCH_BLITZ)
            qa.server.push(SEARCHING_BLITZ)
            qa.lobby.assertSearching()
            qa.checkpoint(SearchAndCancelCheckpoint.Searching)

            qa.lobby.cancelSearch()
            qa.server.awaitSent(CANCEL)
            qa.server.push(NOT_SEARCHING)
            qa.lobby.assertIdle()
            qa.lobby.assertFormatPicked(BLITZ_NAME)
            qa.checkpoint(SearchAndCancelCheckpoint.Cancelled)

            qa.lobby.openFormatPicker()
            qa.lobby.assertRecent(BLITZ_ID)
            qa.checkpoint(SearchAndCancelCheckpoint.RecentPick)
        }

    private companion object {
        const val RANDOM_BATTLE_ID = "gen9randombattle"
        const val RANDOM_BATTLE_NAME = "[Gen 9] Random Battle"
        const val OU_ID = "gen9ou"
        const val VGC_ID = "gen9championsvgc2026regmd"
        const val BLITZ_ID = "gen9randombattleblitz"
        const val BLITZ_NAME = "[Gen 9] Random Battle (Blitz)"
        const val SEARCH_BLITZ = "/search $BLITZ_ID"
        const val CANCEL = "/cancelsearch"
        const val SEARCHING_BLITZ = "|updatesearch|{\"searching\":[\"$BLITZ_ID\"],\"games\":null}"
        const val NOT_SEARCHING = "|updatesearch|{\"searching\":[],\"games\":null}"
    }
}

/** Screenshot points; each has a heading in qa/scenarios/SearchAndCancel.md. */
enum class SearchAndCancelCheckpoint { Picker, Searching, Cancelled, RecentPick }
