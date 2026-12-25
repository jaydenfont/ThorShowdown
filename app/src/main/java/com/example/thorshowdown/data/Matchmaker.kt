package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.NotConnectedException
import com.example.thorshowdown.showdown.ServerText
import com.example.thorshowdown.showdown.ShowdownClient
import com.example.thorshowdown.showdown.ShowdownEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.logging.Logger
import kotlin.time.Duration.Companion.seconds

/**
 * Runs ladder searches: sends the search commands and tracks [state] from the server's replies.
 * A search the server neither confirms nor refuses within 10 seconds ends as [SearchError.NoResponse];
 * the timer runs in [scope]. [formatById] looks up the formats the server says it's searching.
 */
class Matchmaker(
    private val client: ShowdownClient,
    private val scope: CoroutineScope,
    private val formatById: (String) -> FormatInfo?,
) {
    private val _state = MutableStateFlow<SearchState>(SearchState.Idle())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var timeoutJob: Job? = null

    /**
     * Updates [state] from a server event. Returns whether the event is a message that ended a search as
     * [SearchError.Refused] or [SearchError.Interrupted], so it's already shown with the search.
     */
    fun handle(event: ShowdownEvent): Boolean {
        when (event) {
            is ShowdownEvent.Popup -> return onPopup(event.message)
            is ShowdownEvent.PrivateMessage -> return event.fromServer && onSystemMessage(event.message)
            is ShowdownEvent.UpdateSearch -> onUpdateSearch(event.searching)
            is ShowdownEvent.Disconnected -> onDisconnected(event.closedByClient)
            else -> Unit
        }
        return false
    }

    /** The server drops a search with the connection; a drop mid-search is reported, a logout isn't. */
    private fun onDisconnected(closedByClient: Boolean) {
        val wasSearching = _state.value !is SearchState.Idle
        _state.value = if (wasSearching && !closedByClient) SearchState.Idle(SearchError.ConnectionLost) else SearchState.Idle()
    }

    /**
     * Searches the ladder for [format] with [packedTeam] (null for a preset-team format, which gives
     * teams out). Ignored unless idle.
     */
    suspend fun start(
        format: FormatInfo,
        packedTeam: String?,
    ) {
        if (!claimSearch(format)) {
            logger.info { "Ignoring search for ${format.id}: already ${_state.value}" }
            return
        }
        armTimeout()
        send(SEARCH_ACTION) {
            client.useTeam(packedTeam)
            client.search(format.id)
        }
    }

    /** Stops the search and shows idle at once; a late `|updatesearch|` corrects it. A no-op when idle. */
    suspend fun cancel() {
        if (_state.value is SearchState.Idle) {
            logger.info { "Ignoring cancel: not searching" }
            return
        }
        timeoutJob?.cancel()
        _state.value = SearchState.Idle()
        send(CANCEL_ACTION) { client.cancelSearch() }
    }

    /** Forgets any search without telling the server; for when the connection is being closed. */
    fun reset() {
        timeoutJob?.cancel()
        _state.value = SearchState.Idle()
    }

    /** Moves Idle → Requested atomically, so two quick taps can't both send a search. */
    private fun claimSearch(format: FormatInfo): Boolean {
        var claimed = false
        _state.update { current ->
            claimed = current is SearchState.Idle
            if (claimed) SearchState.Requested(format) else current
        }
        return claimed
    }

    /** Replaces any earlier timer, so an old search's timeout can't end a retry. */
    private fun armTimeout() {
        timeoutJob?.cancel()
        timeoutJob =
            scope.launch {
                delay(SEARCH_TIMEOUT)
                _state.update { current -> if (current is SearchState.Requested) SearchState.Idle(SearchError.NoResponse) else current }
            }
    }

    /** Runs [command]; a dead connection ends the search as [SearchError.SendFailed]. */
    private suspend fun send(
        action: String,
        command: suspend () -> Unit,
    ) {
        try {
            command()
        } catch (e: IOException) {
            onSendFailed(action, e)
        } catch (e: NotConnectedException) {
            onSendFailed(action, e)
        }
    }

    private fun onSendFailed(
        action: String,
        cause: Exception,
    ) {
        logger.warning { "Couldn't send $action: ${cause.message}" }
        timeoutJob?.cancel()
        _state.value = SearchState.Idle(SearchError.SendFailed)
    }

    /** The server lists what it's searching; anything else (cancelled, matched, dropped) means idle. */
    private fun onUpdateSearch(searching: List<String>) {
        val format = searching.firstNotNullOfOrNull(formatById)
        _state.value = format?.let { SearchState.Searching(it) } ?: SearchState.Idle()
    }

    /** A server message right after a search, before it's confirmed, is the server refusing it. */
    private fun onSystemMessage(message: String): Boolean {
        val text = ServerText.fromSystemMessage(message) ?: return false
        return endSearch { current -> if (current is SearchState.Requested) SearchError.Refused(text) else null }
    }

    /**
     * Popups can also stop a confirmed search without a later `|updatesearch|` (e.g. the matched
     * opponent went offline), so any popup while searching ends it and shows why.
     */
    private fun onPopup(message: String): Boolean {
        val text = ServerText.fromPopup(message) ?: return false
        return endSearch { current ->
            when (current) {
                is SearchState.Requested -> SearchError.Refused(text)
                is SearchState.Searching -> SearchError.Interrupted(text)
                is SearchState.Idle -> null
            }
        }
    }

    /** Atomically ends the search with the error [errorFor] gives for the current state, if any; returns whether it did. */
    private fun endSearch(errorFor: (SearchState) -> SearchError?): Boolean {
        var ended = false
        _state.update { current ->
            val error = errorFor(current)
            ended = error != null
            if (error != null) SearchState.Idle(error) else current
        }
        return ended
    }

    private companion object {
        val logger: Logger = Logger.getLogger(Matchmaker::class.java.name)
        val SEARCH_TIMEOUT = 10.seconds
        const val SEARCH_ACTION = "search"
        const val CANCEL_ACTION = "cancel search"
    }
}
