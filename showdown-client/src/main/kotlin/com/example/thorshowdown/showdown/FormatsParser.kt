package com.example.thorshowdown.showdown

import java.util.logging.Logger

/**
 * Parses the fields of a `|formats|` message: a flat list where a section marker (empty or `,<column>`)
 * is followed by the section's name, and every other field is `<name>,<hex flags>`.
 */
internal object FormatsParser {
    private val logger = Logger.getLogger(FormatsParser::class.java.name)

    private const val SECTION_MARKER_PREFIX = ","
    private const val LOCAL_LADDER_MARKER = ",LL"
    private const val FLAGS_SEPARATOR = ','

    /** The flags are a bit field written in hexadecimal (base 16): `4f` is 0b1001111. */
    private const val HEX_RADIX = 16

    /** Bit set for formats with a preset team (random battles), which need no `/utm` team. */
    private const val PRESET_TEAM_FLAG = 1

    /** Bit set for formats that can be searched on the ladder. */
    private const val SEARCHABLE_FLAG = 2

    fun parse(fields: List<String>): ShowdownEvent.Formats {
        val formats = mutableListOf<FormatInfo>()
        var section = ""
        var index = 0
        while (index < fields.size) {
            val field = fields[index]
            when {
                field == LOCAL_LADDER_MARKER -> index++
                isSectionMarker(field) -> {
                    section = fields.getOrElse(index + 1) { "" }
                    index += 2
                }
                else -> {
                    format(field, section)?.let(formats::add)
                    index++
                }
            }
        }
        return ShowdownEvent.Formats(formats)
    }

    private fun isSectionMarker(field: String): Boolean = field.isEmpty() || field.startsWith(SECTION_MARKER_PREFIX)

    /** Returns null, logged, for a field whose flags aren't hex, so one odd entry doesn't hide the catalogue. */
    private fun format(
        field: String,
        section: String,
    ): FormatInfo? {
        val name = field.substringBeforeLast(FLAGS_SEPARATOR)
        val flags = field.substringAfterLast(FLAGS_SEPARATOR, missingDelimiterValue = "").toIntOrNull(HEX_RADIX)
        if (name.isEmpty() || flags == null) {
            logger.warning { "Skipping format '$field' in section '$section': no hex flags" }
            return null
        }
        return FormatInfo(
            id = toId(name),
            name = name,
            section = section,
            presetTeam = flags and PRESET_TEAM_FLAG != 0,
            searchable = flags and SEARCHABLE_FLAG != 0,
        )
    }
}
