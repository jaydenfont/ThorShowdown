package com.example.thorshowdown.data.local

/** On-device storage: the saved login, the recently picked formats and the saved teams. */
class LocalDataSource(
    private val credentials: CredentialStore,
    private val formatPreferences: FormatPreferences,
    private val teamStore: TeamStore,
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

    /** The saved teams and the team chosen for each format. */
    suspend fun savedTeams(): SavedTeams = teamStore.load()

    /** Replaces the saved teams with [teams]. */
    suspend fun saveTeams(teams: SavedTeams) = teamStore.save(teams)
}
