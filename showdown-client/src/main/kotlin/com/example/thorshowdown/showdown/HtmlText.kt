package com.example.thorshowdown.showdown

/**
 * Reads the text out of [html] in one pass: tags go, the ends of blocks become line breaks, and entities
 * are decoded once. It isn't a real HTML parser and never throws; markup it can't make sense of stays as text.
 */
internal class HtmlText(
    private val html: String,
) {
    private val text = StringBuilder(html.length)
    private var position = 0

    /** Set once a quote in a tag never closes, so later tags don't search to the end again. */
    private var hasUnclosedQuote = false

    private val lastTagEnd = html.lastIndexOf(TAG_END)

    fun read(): String {
        while (position < html.length) {
            when (html[position]) {
                TAG_START -> readTag()
                ENTITY_START -> readEntity()
                else -> keepCharacter()
            }
        }
        return text.toString()
    }

    private fun keepCharacter() {
        text.append(html[position++])
    }

    private fun readTag() {
        val end = if (startsTag()) tagEnd() else NOT_FOUND
        if (end == NOT_FOUND) {
            keepCharacter()
            return
        }
        val name = tagName()
        position = end + 1
        if (name in LINE_BREAKING_TAGS) text.append(LINE_BREAK)
        if (name in SKIPPED_TAGS) skipContents(name)
    }

    /** `<` starts a tag only before a name, `/`, `!` or `?`; in "1 < 2" it's text. */
    private fun startsTag(): Boolean {
        val next = html.getOrNull(position + 1) ?: return false
        return next.isLetter() || next in TAG_MARKERS
    }

    /** The tag's name in lowercase, with its leading `/` if it's a closing tag. */
    private fun tagName(): String {
        val start = position + 1
        var end = if (html[start] == CLOSING_MARKER) start + 1 else start
        while (end < html.length && html[end].isLetterOrDigit()) end++
        return html.substring(start, end).lowercase()
    }

    /** Where the tag at [position] ends: the first `>` outside quotes, or just the first one if a quote never closes. */
    private fun tagEnd(): Int {
        if (position > lastTagEnd) return NOT_FOUND
        if (!hasUnclosedQuote) {
            val end = tagEndOutsideQuotes()
            if (end != NOT_FOUND) return end
            hasUnclosedQuote = true
        }
        return html.indexOf(TAG_END, position)
    }

    private fun tagEndOutsideQuotes(): Int {
        var quote: Char? = null
        for (index in position until html.length) {
            val character = html[index]
            when {
                quote != null -> if (character == quote) quote = null
                character in QUOTES -> quote = character
                character == TAG_END -> return index
            }
        }
        return NOT_FOUND
    }

    /** Moves to the closing tag of [name] (removed as the next tag), or to the end if it's never closed. */
    private fun skipContents(name: String) {
        val closing = html.indexOf("$TAG_START$CLOSING_MARKER$name", position, ignoreCase = true)
        position = if (closing == NOT_FOUND) html.length else closing
    }

    private fun readEntity() {
        val end = html.indexOfWithin(ENTITY_END, position, MAX_ENTITY_LENGTH)
        val decoded = if (end == NOT_FOUND) null else decode(html.substring(position + 1, end))
        if (decoded == null) {
            keepCharacter()
            return
        }
        text.append(decoded)
        position = end + 1
    }

    /** The character entity [name] stands for, or null if it isn't one we know. */
    private fun decode(name: String): String? {
        if (!name.startsWith(NUMERIC_MARKER)) return NAMED_ENTITIES[name]
        val number = name.removePrefix(NUMERIC_MARKER)
        val isHex = number.startsWith(HEX_MARKER, ignoreCase = true)
        val codePoint = if (isHex) number.drop(HEX_MARKER.length).toIntOrNull(HEX_RADIX) else number.toIntOrNull()
        return codePoint?.takeIf(::isCharacter)?.let { String(Character.toChars(it)) }
    }

    private fun isCharacter(codePoint: Int): Boolean = Character.isValidCodePoint(codePoint) && codePoint !in SURROGATES

    private fun String.indexOfWithin(
        character: Char,
        from: Int,
        maxLength: Int,
    ): Int = (from until minOf(length, from + maxLength)).firstOrNull { this[it] == character } ?: NOT_FOUND

    private companion object {
        const val NOT_FOUND = -1
        const val TAG_START = '<'
        const val TAG_END = '>'
        const val CLOSING_MARKER = '/'
        const val TAG_MARKERS = "/!?"
        const val QUOTES = "\"'"
        const val LINE_BREAK = '\n'
        val LINE_BREAKING_TAGS = setOf("br", "/br", "/p", "/div", "/li", "/tr")
        val SKIPPED_TAGS = setOf("script", "style")

        const val ENTITY_START = '&'
        const val ENTITY_END = ';'
        const val NUMERIC_MARKER = "#"
        const val HEX_MARKER = "x"
        const val HEX_RADIX = 16

        /** Longest entity worth decoding, `&` and `;` included; it bounds how far each `&` looks ahead. */
        const val MAX_ENTITY_LENGTH = 12
        val SURROGATES = Char.MIN_SURROGATE.code..Char.MAX_SURROGATE.code
        val NAMED_ENTITIES =
            mapOf("lt" to "<", "gt" to ">", "amp" to "&", "quot" to "\"", "apos" to "'", "nbsp" to " ")
    }
}
