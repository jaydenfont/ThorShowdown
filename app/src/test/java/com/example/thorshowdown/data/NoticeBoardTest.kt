package com.example.thorshowdown.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticeBoardTest {
    private val board = NoticeBoard()

    @Test
    fun NoticeBoard_SeveralPosted_KeepsThemOldestFirst() {
        board.post(server("one"))
        board.post(server("two"))

        assertEquals(listOf("one", "two"), texts())
    }

    @Test
    fun NoticeBoard_SameContentAlreadyWaiting_IsIgnored() {
        board.post(server("one"))
        board.post(server("two"))

        board.post(server("one"))

        assertEquals(listOf("one", "two"), texts())
    }

    @Test
    fun NoticeBoard_SameContentAfterDismissing_IsShownAgainWithANewId() {
        board.post(server("one"))
        val first = board.notices.value.single()
        board.dismiss(first.id)

        board.post(server("one"))

        val second = board.notices.value.single()
        assertEquals(first.content, second.content)
        assertEquals(false, first.id == second.id)
    }

    @Test
    fun NoticeBoard_ElevenPosted_DropsTheOldest() {
        (1..11).forEach { board.post(server("notice $it")) }

        assertEquals((2..11).map { "notice $it" }, texts())
    }

    @Test
    fun NoticeBoard_DismissAnUnknownId_ChangesNothing() {
        board.post(server("one"))
        val unknownId =
            board.notices.value
                .single()
                .id + 100

        board.dismiss(unknownId)

        assertEquals(listOf("one"), texts())
    }

    @Test
    fun NoticeBoard_Clear_RemovesEveryNotice() {
        board.post(server("one"))
        board.post(server("two"))

        board.clear()

        assertEquals(emptyList<Notice>(), board.notices.value)
    }

    private fun server(text: String) = NoticeContent.FromServer(text)

    private fun texts(): List<String> = board.notices.value.map { (it.content as NoticeContent.FromServer).text }
}
