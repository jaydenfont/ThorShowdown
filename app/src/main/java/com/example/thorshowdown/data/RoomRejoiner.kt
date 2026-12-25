package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.NotConnectedException
import com.example.thorshowdown.showdown.ShowdownClient
import com.example.thorshowdown.showdown.ShowdownEvent
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Logger

/**
 * Gets this connection back into the battles the player is in. A new connection isn't put back in its
 * rooms by the server, so after a reconnect [rejoin] joins every known battle, and every `|updatesearch|`
 * that lists a battle missing from [knownRooms] (one started elsewhere, or before the app restarted)
 * joins that too. Each room is joined once until it opens, fails to open, or the connection drops.
 */
class RoomRejoiner(
    private val client: ShowdownClient,
    private val knownRooms: () -> Set<String>,
) {
    /** Rooms joined whose `|init|` or `|noinit|` hasn't arrived yet. */
    private val pending: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Joins each of [roomIds] not already being joined. */
    suspend fun rejoin(roomIds: Collection<String>) {
        roomIds.filter(pending::add).forEach { join(it) }
    }

    /** Joins battles the server lists that the app doesn't know, and tracks joins as rooms open or fail. */
    suspend fun handle(event: ShowdownEvent) {
        when (event) {
            is ShowdownEvent.UpdateSearch -> rejoin(event.games.keys - knownRooms())
            is ShowdownEvent.RoomInit -> pending.remove(event.roomId)
            is ShowdownEvent.RoomJoinFailed -> pending.remove(event.roomId)
            is ShowdownEvent.Disconnected -> pending.clear()
            else -> Unit
        }
    }

    private suspend fun join(roomId: String) {
        logger.info { "Rejoining $roomId" }
        try {
            client.join(roomId)
        } catch (e: IOException) {
            onJoinFailed(roomId, e)
        } catch (e: NotConnectedException) {
            onJoinFailed(roomId, e)
        }
    }

    private fun onJoinFailed(
        roomId: String,
        error: Exception,
    ) {
        logger.warning { "Couldn't rejoin $roomId: ${error.message}" }
        pending.remove(roomId)
    }

    private companion object {
        val logger: Logger = Logger.getLogger(RoomRejoiner::class.java.name)
    }
}
