package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.local.FormatPreferences
import java.io.IOException

/** In-memory [FormatPreferences]. */
class FakeFormatPreferences(
    var saved: List<String> = emptyList(),
) : FormatPreferences {
    /** When set, the matching function throws it, as if the device's storage had failed. */
    var loadFailure: IOException? = null
    var saveFailure: IOException? = null

    override suspend fun recentFormatIds(): List<String> {
        loadFailure?.let { throw it }
        return saved
    }

    override suspend fun saveRecentFormatIds(ids: List<String>) {
        saveFailure?.let { throw it }
        saved = ids
    }
}
