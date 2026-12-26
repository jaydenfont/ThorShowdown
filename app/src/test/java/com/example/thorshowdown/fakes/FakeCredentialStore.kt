package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.local.CredentialStore
import com.example.thorshowdown.data.local.SavedLogin
import java.io.IOException

/** In-memory [CredentialStore]. */
class FakeCredentialStore(
    var saved: SavedLogin? = null,
) : CredentialStore {
    /** When set, the matching function throws it, as if the device's storage had failed. */
    var loadFailure: IOException? = null
    var saveFailure: IOException? = null
    var clearFailure: IOException? = null

    override suspend fun load(): SavedLogin? {
        loadFailure?.let { throw it }
        return saved
    }

    override suspend fun save(login: SavedLogin) {
        saveFailure?.let { throw it }
        saved = login
    }

    override suspend fun clear() {
        clearFailure?.let { throw it }
        saved = null
    }
}
