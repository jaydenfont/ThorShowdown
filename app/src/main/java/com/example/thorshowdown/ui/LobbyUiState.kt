package com.example.thorshowdown.ui

import com.example.thorshowdown.data.FormatSupport
import com.example.thorshowdown.data.FormatsState
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.data.support
import com.example.thorshowdown.showdown.FormatInfo

/** Bottom screen once logged in and not in a battle: the format picker and the search control. */
data class LobbyUiState(
    val search: SearchState,
    val picker: FormatPickerUiState,
) {
    companion object {
        fun from(
            search: SearchState,
            formats: FormatsState,
        ) = LobbyUiState(search, FormatPickerUiState.from(formats))
    }
}

/**
 * The ladder formats to pick from. [selected] is null until the server's catalogue arrives, and
 * searching needs it. [recent] are the last picks; [sections] list every format under its heading.
 */
data class FormatPickerUiState(
    val selected: FormatOption? = null,
    val recent: List<FormatOption> = emptyList(),
    val sections: List<FormatSection> = emptyList(),
) {
    companion object {
        fun from(formats: FormatsState) =
            FormatPickerUiState(
                selected = formats.selected?.let(::optionOf),
                recent = formats.recent.map(::optionOf),
                sections =
                    formats.formats
                        .orEmpty()
                        .groupBy(FormatInfo::section)
                        .map { (section, inSection) -> FormatSection(section, inSection.map(::optionOf)) },
            )

        private fun optionOf(format: FormatInfo) = FormatOption(format.id, format.name, format.support())
    }
}

/** One format in the picker; only [FormatSupport.Playable] ones can be picked. */
data class FormatOption(
    val id: String,
    val name: String,
    val support: FormatSupport,
)

/** The formats listed under one catalogue heading, in the server's order. */
data class FormatSection(
    val name: String,
    val formats: List<FormatOption>,
)
