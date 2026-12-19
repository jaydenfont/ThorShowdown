package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.local.FormatPreferences

/** In-memory [FormatPreferences]. */
class FakeFormatPreferences(
    var saved: List<String> = emptyList(),
) : FormatPreferences {
    override suspend fun recentFormatIds(): List<String> = saved

    override suspend fun saveRecentFormatIds(ids: List<String>) {
        saved = ids
    }
}
