package com.example.thorshowdown.showdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerTextTest {
    @Test
    fun ServerText_PopupWithEveryPrefixInAnyOrder_DropsThemAndReadsTheRestAsHtml() {
        assertEquals("Hi there", ServerText.fromPopup("|modal||html|<b>Hi</b> there"))
        assertEquals("Hi there", ServerText.fromPopup("|html||wide||modal|<b>Hi</b> there"))
        assertEquals("Hi <b>there</b>", ServerText.fromPopup("|wide||modal|Hi <b>there</b>"))
    }

    @Test
    fun ServerText_PlainPopup_KeepsAngleBracketsAndEntitiesAndBreaksLines() {
        val text = ServerText.fromPopup("1 < 2 & 3 > 2 &amp; <b>||Next line")

        assertEquals("1 < 2 & 3 > 2 &amp; <b>\nNext line", text)
    }

    @Test
    fun ServerText_PopupThatLooksLikeAMessageCommand_IsShownAsIs() {
        assertEquals("/error isn't a prefix here", ServerText.fromPopup("/error isn't a prefix here"))
    }

    @Test
    fun ServerText_SystemMessageWithTextPrefix_DropsThePrefixAndKeepsPlainText() {
        assertEquals("Unknown <b>command</b>", ServerText.fromSystemMessage("/error Unknown <b>command</b>"))
        assertEquals("Hello", ServerText.fromSystemMessage("/text Hello"))
        assertEquals("Bob joined", ServerText.fromSystemMessage("/log Bob joined"))
        assertEquals("No prefix", ServerText.fromSystemMessage("No prefix"))
    }

    @Test
    fun ServerText_SystemMessageWithHtmlPrefix_DropsThePrefixAndTheTags() {
        assertEquals("Hello", ServerText.fromSystemMessage("/raw <i>Hello</i>"))
        assertEquals("Hello", ServerText.fromSystemMessage("/html <i>Hello</i>"))
        assertEquals("Hello, you", ServerText.fromSystemMessage("/uhtml box-1,<i>Hello</i>, you"))
        assertEquals("Hello, you", ServerText.fromSystemMessage("/uhtmlchange box-1,<i>Hello</i>, you"))
    }

    @Test
    fun ServerText_SystemMessageWithDoubleSlash_IsLiteralTextStartingWithASlash() {
        assertEquals("/error is a command", ServerText.fromSystemMessage("//error is a command"))
    }

    @Test
    fun ServerText_SystemMessageWithUnknownCommand_IsNull() {
        assertNull(ServerText.fromSystemMessage("/challenge gen9ou|gen9ou||"))
        assertNull(ServerText.fromSystemMessage("/nonotify Someone did something"))
        assertNull(ServerText.fromSystemMessage("/error"))
        assertNull(ServerText.fromSystemMessage("/uhtml box-without-content"))
    }

    @Test
    fun ServerText_HtmlBlockEndsAndBreaks_BecomeLineBreaks() {
        val html =
            "|html|<p class=\"a\">One</p>Two<br>Three<BR />Four<div>Five</div>" +
                "<ul><li>Six</li></ul><table><tr><td>Seven</td></tr></table>End"

        val text = ServerText.fromPopup(html)

        assertEquals("One\nTwo\nThree\nFourFive\nSix\nSeven\nEnd", text)
    }

    @Test
    fun ServerText_HtmlScriptAndStyle_AreRemovedWithTheirContents() {
        assertEquals("AB", ServerText.fromPopup("|html|A<script type=\"x\">alert('<b>1</b>')</SCRIPT><style>b { color: red }</style>B"))
        assertEquals("A", ServerText.fromPopup("|html|A<script>never closed"))
    }

    @Test
    fun ServerText_HtmlEntities_AreDecodedOnceAfterTagsAreRemoved() {
        assertEquals("<b>", ServerText.fromPopup("|html|&lt;b&gt;"))
        assertEquals("&lt;", ServerText.fromPopup("|html|&amp;lt;"))
        assertEquals("\"a\" 'b' 'c' /d e", ServerText.fromPopup("|html|&quot;a&quot; &apos;b&apos; &#39;c&#39; &#x2F;d&nbsp;e"))
        assertEquals("\uD83D\uDE00", ServerText.fromPopup("|html|&#128512;"))
    }

    @Test
    fun ServerText_UnknownOrImpossibleEntities_AreKeptAsTheyAre() {
        val text = ServerText.fromPopup("|html|AT&T &bogus; &#99999999999; &#xD800; & ;")

        assertEquals("AT&T &bogus; &#99999999999; &#xD800; & ;", text)
    }

    @Test
    fun ServerText_BrokenMarkup_KeepsTheTextAndNeverThrows() {
        assertEquals("1 < 2", ServerText.fromPopup("|html|1 < 2"))
        assertEquals("before <b unclosed", ServerText.fromPopup("|html|before <b unclosed"))
        assertEquals("tail <", ServerText.fromPopup("|html|tail <"))
        assertEquals("tail &", ServerText.fromPopup("|html|tail &"))
        assertEquals("one two", ServerText.fromPopup("|html|</b>one <a title=\"2 > 1\">two</a></p></p>"))
        assertEquals("one two", ServerText.fromPopup("|html|one <a title=\"never closed>two</a>"))
    }

    @Test(timeout = LINEAR_TIME_LIMIT_MS)
    fun ServerText_HugeBrokenMarkup_TakesLinearTime() {
        listOf("<a", "<a \"", "<script", "&", "</", "\n \n").forEach { piece ->
            ServerText.fromPopup("|html|" + piece.repeat(HUGE_REPEATS))
            ServerText.fromPopup("|html|" + piece.repeat(HUGE_REPEATS) + ">")
        }
    }

    @Test
    fun ServerText_ControlCharactersAndExtraBlankLines_AreCleanedUp() {
        val text = ServerText.fromPopup("||  One\u0000\u0007||||||  ||||Two\r\nThree||||")

        assertEquals("One\n\nTwo\nThree", text)
        assertEquals("AB", ServerText.fromPopup("|html|A&#7;&#0;B"))
    }

    @Test
    fun ServerText_NothingToShow_IsNull() {
        assertNull(ServerText.fromPopup(""))
        assertNull(ServerText.fromPopup(" |||| "))
        assertNull(ServerText.fromPopup("|modal||html|<br><img src=\"x\">&nbsp;"))
        assertNull(ServerText.fromSystemMessage("/text  "))
    }

    @Test
    fun ServerText_LongText_IsCutToTheLimitAndEndsInAnEllipsis() {
        val exact = "a".repeat(MAX_LENGTH)

        assertEquals(exact, ServerText.fromPopup(exact))
        val cut = requireNotNull(ServerText.fromPopup(exact + "b"))
        assertEquals("a".repeat(MAX_LENGTH - 1) + "…", cut)
    }

    @Test
    fun ServerText_LongTextCutInsideAnEmoji_DropsTheWholeEmoji() {
        val text = requireNotNull(ServerText.fromPopup("a".repeat(MAX_LENGTH - 2) + "\uD83D\uDE00\uD83D\uDE00"))

        assertEquals("a".repeat(MAX_LENGTH - 2) + "…", text)
        assertTrue(text.none(Char::isSurrogate))
    }

    @Test(timeout = LINEAR_TIME_LIMIT_MS)
    fun ServerText_PopupWithAHugeRunOfPrefixes_IsReadInLinearTime() {
        assertEquals("Hi", ServerText.fromPopup("|wide|".repeat(HUGE_PREFIX_REPEATS) + "Hi"))
    }

    @Test
    fun ServerText_TextToLimit_IsKeptAsSentUpToTheLimit() {
        assertEquals("[Invalid choice] a||<b>", ServerText.limited("[Invalid choice] a||<b>"))
        assertEquals("a".repeat(MAX_LENGTH), ServerText.limited("a".repeat(MAX_LENGTH)))
        assertEquals("a".repeat(MAX_LENGTH - 1) + "…", ServerText.limited("a".repeat(MAX_LENGTH + 1)))
    }

    @Test
    fun ServerText_RealName_IsKeptAsSent() {
        listOf("Tatsugiri-Droopy", "10,000,000 Volt Thunderbolt", "Farfetch\u2019d-Galar", "Flabébé", "Type: Null", "").forEach { name ->
            assertEquals(name, ServerText.limitedName(name))
        }
    }

    @Test
    fun ServerText_NameWithLineBreaksOrControlCharacters_IsPutOnOneLine() {
        assertEquals("Ghol dengo", ServerText.limitedName("\n\nGhol\r\n\u2028\u2029\u0085\u000B\u000C\tdengo\u0000\n"))
        assertEquals("", ServerText.limitedName("\n".repeat(HUGE_REPEATS)))
    }

    @Test
    fun ServerText_LongName_IsCutToTheLimitAndEndsInAnEllipsis() {
        val exact = "a".repeat(MAX_NAME_LENGTH)

        assertEquals(exact, ServerText.limitedName(exact))
        assertEquals("a".repeat(MAX_NAME_LENGTH - 1) + "…", ServerText.limitedName(exact + "b"))
        assertEquals(
            "a".repeat(MAX_NAME_LENGTH - 2) + "…",
            ServerText.limitedName(
                "a".repeat(MAX_NAME_LENGTH - 2) + "\uD83D\uDE00\uD83D\uDE00",
            ),
        )
    }

    private companion object {
        const val HUGE_PREFIX_REPEATS = 1_000_000
        const val MAX_LENGTH = 2_000
        const val MAX_NAME_LENGTH = 64
        const val HUGE_REPEATS = 200_000
        const val LINEAR_TIME_LIMIT_MS = 10_000L
    }
}
