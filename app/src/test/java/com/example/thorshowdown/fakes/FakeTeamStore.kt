package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.data.local.TeamStore

/** In-memory [TeamStore]. */
class FakeTeamStore(
    var saved: SavedTeams = SavedTeams(),
) : TeamStore {
    override suspend fun load(): SavedTeams = saved

    override suspend fun save(teams: SavedTeams) {
        saved = teams
    }
}
