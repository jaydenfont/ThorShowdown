package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.ServerText
import com.example.thorshowdown.showdown.ShowdownEvent
import java.util.logging.Logger

/** Posts what the server says to the player (popups and its private messages) on [notices]. */
class ServerMessages(
    private val notices: NoticeBoard,
) {
    /** Handles a message from the server; it isn't posted if it's already [shownBySearch]. Ignores everything else. */
    fun handle(
        event: ShowdownEvent,
        shownBySearch: Boolean,
    ) {
        val text = textOf(event) ?: return
        logger.warning { "Message from Showdown: $text" }
        if (!shownBySearch) notices.post(NoticeContent.FromServer(text))
    }

    private fun textOf(event: ShowdownEvent): String? =
        when (event) {
            is ShowdownEvent.Popup -> ServerText.fromPopup(event.message)
            is ShowdownEvent.PrivateMessage -> if (event.fromServer) ServerText.fromSystemMessage(event.message) else null
            else -> null
        }

    private companion object {
        val logger: Logger = Logger.getLogger(ServerMessages::class.java.name)
    }
}
