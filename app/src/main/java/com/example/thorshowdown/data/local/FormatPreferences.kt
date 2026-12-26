package com.example.thorshowdown.data.local

/**
 * Persists the formats the user picked most recently. Every function throws [java.io.IOException] when
 * storage fails, and nothing else.
 */
interface FormatPreferences {
    /** Format IDs, most recent first; empty if none were saved. */
    suspend fun recentFormatIds(): List<String>

    /** Replaces the saved list with [ids], most recent first. */
    suspend fun saveRecentFormatIds(ids: List<String>)
}
