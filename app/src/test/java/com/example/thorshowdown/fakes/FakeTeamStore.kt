package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.data.local.TeamStore
import java.io.IOException

/** In-memory [TeamStore]. */
class FakeTeamStore(
    var saved: SavedTeams = SavedTeams(),
) : TeamStore {
    /** When set, the matching function throws it, as if the device's storage had failed. */
    var loadFailure: IOException? = null
    var saveFailure: IOException? = null

    /** How many times [save] was called, whether or not it failed. */
    var saveCalls = 0
        private set

    override suspend fun load(): SavedTeams {
        loadFailure?.let { throw it }
        return saved
    }

    override suspend fun save(teams: SavedTeams) {
        saveCalls++
        saveFailure?.let { throw it }
        saved = teams
    }
}
