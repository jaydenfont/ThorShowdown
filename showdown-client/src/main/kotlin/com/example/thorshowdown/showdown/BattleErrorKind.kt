package com.example.thorshowdown.showdown

/** What a battle's `|error|` rejected. */
public enum class BattleErrorKind {
    /** Taking back a choice: the turn already ran, or undoing would reveal hidden information. */
    UndoRefused,

    /** A choice that isn't allowed; the player may choose again. */
    InvalidChoice,

    /** A choice that turned out not to be available; a corrected request follows. */
    UnavailableChoice,

    /** Anything else, such as a refused chat command. */
    Other,

    ;

    internal companion object {
        private const val INVALID_CHOICE_PREFIX = "[Invalid choice]"
        private const val UNAVAILABLE_CHOICE_PREFIX = "[Unavailable choice]"
        private val UNDO_REFUSED_PREFIXES =
            listOf("$INVALID_CHOICE_PREFIX Can't undo", "$INVALID_CHOICE_PREFIX Sorry, too late to cancel")

        /** The kind of the error saying [message]. */
        fun of(message: String): BattleErrorKind =
            when {
                UNDO_REFUSED_PREFIXES.any(message::startsWith) -> UndoRefused
                message.startsWith(INVALID_CHOICE_PREFIX) -> InvalidChoice
                message.startsWith(UNAVAILABLE_CHOICE_PREFIX) -> UnavailableChoice
                else -> Other
            }
    }
}
