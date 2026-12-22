package com.example.thorshowdown.fakes

import com.example.thorshowdown.teams.PasteFetcher
import java.io.IOException

/** Returns the paste JSON in [pastes] by ID; any other ID fails like a dead link. */
class FakePasteFetcher(
    var pastes: Map<String, String> = emptyMap(),
) : PasteFetcher {
    override suspend fun fetch(pasteId: String): String = pastes[pasteId] ?: throw IOException(NOT_FOUND)

    private companion object {
        const val NOT_FOUND = "HTTP 404"
    }
}
