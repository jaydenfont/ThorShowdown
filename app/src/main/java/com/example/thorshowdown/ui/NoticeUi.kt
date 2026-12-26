package com.example.thorshowdown.ui

import com.example.thorshowdown.data.Notice
import com.example.thorshowdown.data.NoticeContent

/** The notice on show, and how many [more] wait behind it. */
data class NoticeUi(
    val id: Long,
    val content: NoticeContent,
    val more: Int,
) {
    companion object {
        /** The oldest of [waiting] (oldest first), or null when none are. */
        fun from(waiting: List<Notice>): NoticeUi? = waiting.firstOrNull()?.let { NoticeUi(it.id, it.content, more = waiting.size - 1) }
    }
}
