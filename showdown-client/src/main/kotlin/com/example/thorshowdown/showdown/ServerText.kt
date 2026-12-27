package com.example.thorshowdown.showdown

/**
 * Turns the raw text of a server message into plain text a player can read, or null if there is nothing
 * to show. The result is never markup: tags are removed, and what's left is meant to be shown as is.
 */
public object ServerText {
    private const val MAX_LENGTH = 2_000

    /** More than twice the longest name in the game ("Menacing Moonraze Maelstrom", 27). */
    private const val MAX_NAME_LENGTH = 64
    private const val SPACE = ' '
    private const val ELLIPSIS = "…"
    private const val LINE_BREAK = '\n'

    /** Showdown marks line breaks inside one protocol line with `||`. */
    private const val PROTOCOL_LINE_BREAK = "||"

    private const val POPUP_HTML_PREFIX = "|html|"
    private val POPUP_PREFIXES = listOf("|modal|", "|wide|", POPUP_HTML_PREFIX)

    private const val COMMAND_MARKER = "/"
    private const val LITERAL_SLASH_PREFIX = "//"
    private const val BLOCK_ID_SEPARATOR = ","
    private val TEXT_COMMANDS = listOf("/error ", "/text ", "/log ")
    private val HTML_COMMANDS = listOf("/raw ", "/html ")

    /** Commands whose text starts with a block ID and a comma. */
    private val HTML_BLOCK_COMMANDS = listOf("/uhtml ", "/uhtmlchange ")

    /** The text of a `|popup|`. */
    public fun fromPopup(message: String): String? {
        var textStart = 0
        var isHtml = false
        while (true) {
            val prefix = POPUP_PREFIXES.firstOrNull { message.startsWith(it, textStart) } ?: break
            isHtml = isHtml || prefix == POPUP_HTML_PREFIX
            textStart += prefix.length
        }
        val text = message.substring(textStart)
        return if (isHtml) readableHtml(text) else readable(text)
    }

    /** The text of a private message from the server. */
    public fun fromSystemMessage(message: String): String? {
        TEXT_COMMANDS.firstOrNull(message::startsWith)?.let { return readable(message.removePrefix(it)) }
        HTML_COMMANDS.firstOrNull(message::startsWith)?.let { return readableHtml(message.removePrefix(it)) }
        HTML_BLOCK_COMMANDS.firstOrNull(message::startsWith)?.let {
            return readableHtml(message.removePrefix(it).substringAfter(BLOCK_ID_SEPARATOR, missingDelimiterValue = ""))
        }
        return when {
            message.startsWith(LITERAL_SLASH_PREFIX) -> readable(message.removePrefix(COMMAND_MARKER))
            isCommand(message) -> null
            else -> readable(message)
        }
    }

    /** [text] as the server sent it, cut to the length every server text is limited to. For battle errors. */
    public fun limited(text: String): String = cut(text, MAX_LENGTH)

    /**
     * [name] on one line and at most 64 characters long, for the name of a Pokémon, move or type inside a
     * layout. Real names stay as they are. Only for showing: look things up by the name as sent.
     */
    public fun limitedName(name: String): String = cut(onOneLine(name), MAX_NAME_LENGTH)

    /** Every run of white space, line breaks and control characters becomes one space, and none at the ends. */
    private fun onOneLine(text: String): String =
        buildString {
            text.forEach { character ->
                when {
                    !character.isWhitespace() && !character.isISOControl() -> append(character)
                    isNotEmpty() && last() != SPACE -> append(SPACE)
                }
            }
        }.trimEnd()

    private fun cut(
        text: String,
        maxLength: Int,
    ): String {
        if (text.length <= maxLength) return text
        val kept = text.take(maxLength - ELLIPSIS.length)
        val withoutHalfCharacter = if (kept.last().isHighSurrogate()) kept.dropLast(1) else kept
        return withoutHalfCharacter + ELLIPSIS
    }

    private fun isCommand(message: String): Boolean = message.startsWith(COMMAND_MARKER) && message.getOrNull(1)?.isLetter() == true

    private fun readableHtml(html: String): String? = tidy(HtmlText(html.withLineBreaks()).read())

    private fun readable(text: String): String? = tidy(text.withLineBreaks())

    private fun String.withLineBreaks(): String = replace(PROTOCOL_LINE_BREAK, LINE_BREAK.toString())

    /** Removes control characters and surplus blank lines, trims, and cuts to [MAX_LENGTH]; null when nothing is left. */
    private fun tidy(text: String): String? {
        val printable = text.filter { it == LINE_BREAK || !it.isISOControl() }
        return withSingleBlankLines(printable).trim().ifEmpty { null }?.let(::limited)
    }

    private fun withSingleBlankLines(text: String): String {
        var previousIsBlank = false
        return text
            .lineSequence()
            .filter { line ->
                val keep = line.isNotBlank() || !previousIsBlank
                previousIsBlank = line.isBlank()
                keep
            }.joinToString(LINE_BREAK.toString()) { line -> line.ifBlank { "" } }
    }
}
