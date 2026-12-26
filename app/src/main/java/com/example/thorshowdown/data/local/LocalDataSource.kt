package com.example.thorshowdown.data.local

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.IOException

/**
 * On-device storage: the saved login, the recently picked formats and the saved teams.
 *
 * Storage failures end here: a failed read is the same as nothing saved, a failed save or delete changes
 * nothing on the device, and each is reported on [failures]. So is a damaged file that was replaced,
 * which the stores mark in [resets].
 */
class LocalDataSource(
    private val credentials: CredentialStore,
    private val formatPreferences: FormatPreferences,
    private val teamStore: TeamStore,
    private val resets: StorageResets = StorageResets(),
) {
    /** Unlimited, so failures from before the collector starts aren't lost. */
    private val failureChannel = Channel<StorageFailure>(Channel.UNLIMITED)

    /** Failures and resets since the app started, in order. The Repository is the only collector. */
    val failures: Flow<StorageFailure> = failureChannel.receiveAsFlow()

    /** The login that couldn't be saved, kept so the app can still reconnect until it closes. */
    @Volatile private var unsavedLogin: SavedLogin? = null

    /** Why the saved teams couldn't be read; while set, saving would overwrite teams the player never saw. */
    @Volatile private var teamsReadFailure: IOException? = null

    /** The saved login (or the one that couldn't be saved), or null if there is none. */
    suspend fun savedLogin(): SavedLogin? = unsavedLogin ?: attempt(StoreKind.Login, StorageOperation.Read, { null }) { credentials.load() }

    /** Saves [login], replacing any previous one. */
    suspend fun saveLogin(login: SavedLogin) {
        val saved = succeeds(StoreKind.Login, StorageOperation.Save) { credentials.save(login) }
        unsavedLogin = login.takeUnless { saved }
    }

    /** Removes the saved login. */
    suspend fun forgetLogin() {
        unsavedLogin = null
        succeeds(StoreKind.Login, StorageOperation.Delete) { credentials.clear() }
    }

    /** Recently picked format IDs, most recent first. */
    suspend fun recentFormatIds(): List<String> =
        attempt(StoreKind.Formats, StorageOperation.Read, { emptyList() }) { formatPreferences.recentFormatIds() }

    /** Replaces the recently picked format IDs with [ids], most recent first. */
    suspend fun saveRecentFormatIds(ids: List<String>) {
        succeeds(StoreKind.Formats, StorageOperation.Save) { formatPreferences.saveRecentFormatIds(ids) }
    }

    /** The saved teams and the team chosen for each format. */
    suspend fun savedTeams(): SavedTeams =
        attempt(
            StoreKind.Teams,
            StorageOperation.Read,
            onFailure = {
                teamsReadFailure = it
                SavedTeams()
            },
        ) { teamStore.load() }

    /** Replaces the saved teams with [teams]. Fails without touching the device if they couldn't be read before. */
    suspend fun saveTeams(teams: SavedTeams) {
        succeeds(StoreKind.Teams, StorageOperation.Save) {
            teamsReadFailure?.let { throw IOException(TEAMS_NOT_READ, it) }
            teamStore.save(teams)
        }
    }

    /** Runs a [block] that saves or deletes; returns whether it worked. */
    private suspend fun succeeds(
        store: StoreKind,
        operation: StorageOperation,
        block: suspend () -> Unit,
    ): Boolean =
        attempt(store, operation, onFailure = { false }) {
            block()
            true
        }

    /**
     * Runs [block], an [operation] on [store], and reports how it went: its failure, answered with
     * [onFailure], or else a reset that happened on the way. A reset is only certain once the operation
     * worked, so a failure drops its mark, and one operation never reports both.
     */
    private suspend fun <T> attempt(
        store: StoreKind,
        operation: StorageOperation,
        onFailure: (IOException) -> T,
        block: suspend () -> T,
    ): T {
        val result =
            try {
                block()
            } catch (e: IOException) {
                resets.take(store)
                failureChannel.trySend(StorageFailure(store, operation, e))
                return onFailure(e)
            }
        resets.take(store)?.let { failureChannel.trySend(StorageFailure(store, StorageOperation.Reset, it)) }
        return result
    }

    private companion object {
        const val TEAMS_NOT_READ = "Not saving teams: the saved ones couldn't be read"
    }
}
