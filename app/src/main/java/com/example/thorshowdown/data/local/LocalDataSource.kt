package com.example.thorshowdown.data.local

/** On-device storage: the saved login and the recently picked formats. */
class LocalDataSource(
    private val credentials: CredentialStore,
    private val formatPreferences: FormatPreferences,
) {
    /** The saved login, or null if there is none. */
    suspend fun savedLogin(): SavedLogin? = credentials.load()

    /** Saves [login], replacing any previous one. */
    suspend fun saveLogin(login: SavedLogin) = credentials.save(login)

    /** Removes the saved login. */
    suspend fun forgetLogin() = credentials.clear()

    /** Recently picked format IDs, most recent first. */
    suspend fun recentFormatIds(): List<String> = formatPreferences.recentFormatIds()

    /** Replaces the recently picked format IDs with [ids], most recent first. */
    suspend fun saveRecentFormatIds(ids: List<String>) = formatPreferences.saveRecentFormatIds(ids)
}
