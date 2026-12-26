package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.data.local.StoreKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/** Something the player should read. Shown until dismissed. */
data class Notice(
    val id: Long,
    val content: NoticeContent,
)

/** What a [Notice] says. */
sealed interface NoticeContent {
    /** A message from the Showdown server; [text] is plain text (see `ServerText`). */
    data class FromServer(
        val text: String,
    ) : NoticeContent

    /** An [operation] on [store] that failed, or a damaged [store] that was reset. */
    data class Storage(
        val store: StoreKind,
        val operation: StorageOperation,
    ) : NoticeContent

    /** The diagnostic log couldn't be prepared for sharing. */
    data object LogNotExported : NoticeContent
}

/** Notices waiting to be read, oldest first. At most [MAX_WAITING] wait; a new one pushes out the oldest. */
class NoticeBoard {
    private val mutableNotices = MutableStateFlow<List<Notice>>(emptyList())
    val notices: StateFlow<List<Notice>> = mutableNotices.asStateFlow()

    private val lastId = AtomicLong()

    /** Adds [content]; ignored if the same content is already waiting. */
    fun post(content: NoticeContent) {
        val notice = Notice(lastId.incrementAndGet(), content)
        mutableNotices.update { waiting ->
            if (waiting.any { it.content == content }) waiting else (waiting + notice).takeLast(MAX_WAITING)
        }
    }

    /** Removes the notice with [id]; ignored if it's gone. */
    fun dismiss(id: Long) {
        mutableNotices.update { waiting -> waiting.filterNot { it.id == id } }
    }

    /** Removes every notice. */
    fun clear() {
        mutableNotices.value = emptyList()
    }

    private companion object {
        const val MAX_WAITING = 10
    }
}
