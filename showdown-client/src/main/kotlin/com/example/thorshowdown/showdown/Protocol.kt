package com.example.thorshowdown.showdown

/** Wire-level constants of the Showdown protocol. */
internal object Protocol {
    const val FIELD_SEPARATOR = "|"
    const val LINE_SEPARATOR = "\n"
    const val CARRIAGE_RETURN = "\r"
    const val ROOM_MARKER = ">"
    const val TRUE_FLAG = "1"

    /** Separates a command from its arguments, and the words of a choice. */
    const val ARG_SEPARATOR = " "

    /** Argument of `/timer` that turns the battle timer on. */
    const val TIMER_ON = "on"

    /** Outbound slash commands. */
    object Command {
        const val TRN = "/trn"
        const val USE_TEAM = "/utm"
        const val SEARCH = "/search"
        const val CANCEL_SEARCH = "/cancelsearch"
        const val JOIN = "/join"
        const val LEAVE = "/leave"
        const val CHOOSE = "/choose"
        const val FORFEIT = "/forfeit"
        const val TIMER = "/timer"
    }

    /** Words used inside a `/choose` command. */
    object Choice {
        const val MOVE = "move"
        const val SWITCH = "switch"
        const val TERASTALLIZE = "terastallize"
        const val MEGA = "mega"
        const val ULTRA = "ultra"
        const val DEFAULT = "default"
        const val UNDO = "undo"
        const val PASS = "pass"

        /** Joins the slots' actions in one choice, e.g. `move 1 +1, pass`. */
        const val SLOT_SEPARATOR = ", "
        const val TEAM = "team"

        /** Joins the slots of a team order, e.g. `3,1,2`. */
        const val TEAM_SLOT_SEPARATOR = ","
    }

    /** The first field of `|noinit|`: why a room couldn't be joined. */
    object NoInitReason {
        const val NONEXISTENT = "nonexistent"
        const val JOIN_FAILED = "joinfailed"
    }

    /** Message types the parser turns into typed events. */
    object MessageType {
        const val CHALLSTR = "challstr"
        const val TURN = "turn"
        const val CLEAR_POKE = "clearpoke"
        const val POKE = "poke"
        const val TEAM_PREVIEW = "teampreview"
        const val UPDATE_USER = "updateuser"
        const val NAME_TAKEN = "nametaken"
        const val POPUP = "popup"
        const val PRIVATE_MESSAGE = "pm"
        const val INIT = "init"
        const val TITLE = "title"
        const val DEINIT = "deinit"
        const val NO_INIT = "noinit"
        const val SENT_CHOICE = "sentchoice"
        const val WIN = "win"
        const val TIE = "tie"
        const val ERROR = "error"
        const val BIG_ERROR = "bigerror"
        const val INACTIVE = "inactive"
        const val INACTIVE_OFF = "inactiveoff"
        const val UPDATE_SEARCH = "updatesearch"
        const val FORMATS = "formats"
        const val REQUEST = "request"
        const val SWITCH = "switch"
        const val DRAG = "drag"
        const val MOVE = "move"
        const val DAMAGE = "-damage"
        const val HEAL = "-heal"
        const val FAINT = "faint"
        const val STATUS = "-status"
        const val CURE_STATUS = "-curestatus"
        const val BOOST = "-boost"
        const val UNBOOST = "-unboost"
        const val WEATHER = "-weather"
        const val CANT = "cant"
        const val TERASTALLIZE = "-terastallize"
        const val MEGA = "-mega"
        const val BURST = "-burst"
        const val SWAP = "swap"
        const val DETAILS_CHANGE = "detailschange"
        const val FORME_CHANGE = "-formechange"
        const val REPLACE = "replace"
        const val ACTIVATE = "-activate"
        const val GENERATION = "gen"
        const val RULE = "rule"
        const val START = "-start"
        const val END = "-end"
        const val TRANSFORM = "-transform"
    }
}
