package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.StorageFailure
import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.data.local.StoreKind
import java.util.logging.Level
import java.util.logging.Logger

/** Tells the player, on [notices], when something on the device couldn't be read or saved, or was reset. */
class StorageNotices(
    private val notices: NoticeBoard,
) {
    /** Logs [failure] and posts a notice for it, unless it makes no difference to the player. */
    fun handle(failure: StorageFailure) {
        logger.log(Level.WARNING, "Storage: ${failure.operation} of ${failure.store} went wrong", failure.cause)
        if (!failure.isHarmless()) notices.post(NoticeContent.Storage(failure.store, failure.operation))
    }

    /** Unread recent formats only mean the default format is picked. */
    private fun StorageFailure.isHarmless(): Boolean = store == StoreKind.Formats && operation == StorageOperation.Read

    private companion object {
        val logger: Logger = Logger.getLogger(StorageNotices::class.java.name)
    }
}
